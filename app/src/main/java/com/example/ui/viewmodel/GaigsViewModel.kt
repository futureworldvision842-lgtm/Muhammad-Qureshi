package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.ApiResult
import com.example.data.GaigsNetworkClient
import com.example.data.GaigsRepository
import com.example.data.LedgerVerifyResult
import com.example.domain.crypto.HashChain
import com.example.domain.logic.*
import com.example.domain.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

data class DeviceTelemetry(
    val deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}",
    val batteryPercent: Int = -1,
    val charging: Boolean = false,
    val networkAvailable: Boolean = false,
    val appVersion: String = BuildConfig.VERSION_NAME
)

data class GaigsUiState(
    val isLoading: Boolean = true,
    val authBusy: Boolean = false,
    val authError: String? = null,
    val persisted: GaigsPersistedState = GaigsPersistedState(),
    val currentRoute: GaigsRoute = GaigsRoute.Overview,
    val routeHistory: List<GaigsRoute> = emptyList(),
    val feedFilter: String = "All",
    val feedMode: String = "for-you",
    val missionLoading: Boolean = false,
    val missionBrief: MissionBrief = MissionBrief(),
    val jarvisAgents: List<JarvisAgentInfo> = emptyList(),
    val jarvisAgentMessage: String = "Personal mobile JARVIS is active. Pair a PC bridge only when you want local agents here.",
    val jarvisChecking: Boolean = false,
    val jarvisChat: List<JarvisChatMessage> = emptyList(),
    val jarvisModeLabel: String = "Local core · human approval required",
    val deviceTelemetry: DeviceTelemetry = DeviceTelemetry(),
    val creatorLibrary: CreatorLibraryIndex = CreatorLibraryIndex(),
    val toastMessage: String? = null,
    val latestBallotReceipt: GovernanceBallotReceipt? = null,
    val ledgerVerifyResult: LedgerVerifyResult? = null,
    val pendingDraftType: String? = null, // "post" | "proposal"
    val pendingDraftTitle: String = "",
    val pendingDraftText: String = "",
    val pendingDraftLocation: String = "",
    val pendingDraftScope: String = "Global"
)

class GaigsViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = GaigsRepository(application)
    private val api = GaigsNetworkClient()

    private val _uiState = MutableStateFlow(GaigsUiState())
    val uiState: StateFlow<GaigsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val loaded = repo.loadState()
            val lib = repo.loadCreatorLibrary()
            val telemetry = readDeviceTelemetry()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    persisted = loaded,
                    creatorLibrary = lib,
                    deviceTelemetry = telemetry,
                    jarvisAgents = buildBaselineAgents(telemetry.networkAvailable),
                    jarvisChat = listOf(
                        JarvisChatMessage(
                            id = "welcome",
                            isUser = false,
                            text = "I am JARVIS, your private civic assistant. I can navigate workspaces, fetch live public mission signals, or open drafts—only you can publish, vote, approve members, or move credits.",
                            timestamp = nowLabel()
                        )
                    )
                )
            }
            if (!loaded.sessionToken.isNullOrBlank()) {
                syncRemoteAccount(loaded.sessionToken)
            }
        }
    }

    private fun updatePersisted(transform: (GaigsPersistedState) -> GaigsPersistedState) {
        val next = transform(_uiState.value.persisted)
        _uiState.update { it.copy(persisted = next) }
        viewModelScope.launch { repo.saveState(next) }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun dismissBallotReceipt() {
        _uiState.update { it.copy(latestBallotReceipt = null) }
    }

    fun dismissLedgerVerify() {
        _uiState.update { it.copy(ledgerVerifyResult = null) }
    }

    fun clearPendingDraft() {
        _uiState.update {
            it.copy(
                pendingDraftType = null,
                pendingDraftTitle = "",
                pendingDraftText = "",
                pendingDraftLocation = ""
            )
        }
    }

    fun openPostDraft(
        title: String = "",
        text: String = "",
        location: String = "",
        scope: String = "Global"
    ) {
        _uiState.update {
            it.copy(
                pendingDraftType = "post",
                pendingDraftTitle = title,
                pendingDraftText = text,
                pendingDraftLocation = location,
                pendingDraftScope = scope
            )
        }
    }

    fun openProposalDraft(title: String = "") {
        _uiState.update {
            it.copy(
                pendingDraftType = "proposal",
                pendingDraftTitle = title
            )
        }
    }

    fun activeUid(): String =
        _uiState.value.persisted.user?.uid?.ifBlank { null }
            ?: _uiState.value.persisted.user?.email?.ifBlank { null }
            ?: "offline-member"

    fun isCloudConnected(): Boolean =
        _uiState.value.persisted.user?.accountMode == "sites" &&
            !_uiState.value.persisted.sessionToken.isNullOrBlank()

    // -------------------- AUTH --------------------

    fun registerAccount(fullName: String, email: String, password: String, country: String, city: String) {
        val name = fullName.trim()
        val mail = email.trim().lowercase()
        if (name.length < 2 || !mail.contains("@") || password.length < 10 || country.isBlank() || city.isBlank()) {
            _uiState.update {
                it.copy(authError = "Enter a valid name, email, country, city, and password of at least 10 characters.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            when (val res = api.registerAccount(name, mail, password, country.trim(), city.trim())) {
                is ApiResult.Success -> {
                    val data = res.data
                    updatePersisted {
                        it.copy(
                            user = data.user,
                            sessionToken = data.sessionToken,
                            wallet = data.wallet,
                            transactions = data.transactions,
                            notifications = listOf(
                                AppNotification(
                                    id = "n_welcome",
                                    title = "Shared account connected",
                                    body = "Your GAIGS Credits ledger and scoped account are active.",
                                    time = "Just now"
                                )
                            ) + it.notifications
                        )
                    }
                    _uiState.update { it.copy(authBusy = false, currentRoute = GaigsRoute.Overview) }
                    refreshRemoteFeedAndProposals()
                    showToast("Account created and connected.")
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(authBusy = false, authError = res.message) }
                }
            }
        }
    }

    fun loginAccount(email: String, password: String) {
        val mail = email.trim().lowercase()
        if (!mail.contains("@") || password.isBlank()) {
            _uiState.update { it.copy(authError = "Enter your email and password.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            when (val res = api.loginAccount(mail, password)) {
                is ApiResult.Success -> {
                    val data = res.data
                    updatePersisted {
                        it.copy(
                            user = data.user,
                            sessionToken = data.sessionToken,
                            wallet = data.wallet
                        )
                    }
                    _uiState.update { it.copy(authBusy = false, currentRoute = GaigsRoute.Overview) }
                    syncRemoteAccount(data.sessionToken)
                    showToast("Signed in to GAIGS.")
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(authBusy = false, authError = res.message) }
                }
            }
        }
    }

    fun enterPreviewMode(nameInput: String, countryInput: String, cityInput: String) {
        val cleanName = nameInput.trim().ifBlank { "Community Member" }
        val cleanCountry = countryInput.trim().ifBlank { "Pakistan" }
        val cleanCity = cityInput.trim().ifBlank { "Islamabad" }
        val uid = "preview_${HashChain.sha256("$cleanName|$cleanCity").take(10)}"
        val user = UserProfile(
            uid = uid,
            name = cleanName,
            email = "preview@local.device",
            country = cleanCountry,
            city = cleanCity,
            skills = "Community coordination, Civic research",
            accountMode = "preview"
        )
        val wallet = WalletAccount(
            id = "GAIGS-${uid.takeLast(8).uppercase()}",
            currency = "GCR",
            available = 0,
            reserved = 0,
            status = "preview",
            createdAt = Instant.now().toString()
        )
        updatePersisted { state ->
            state.copy(
                user = user,
                sessionToken = null,
                wallet = wallet,
                notifications = if (state.notifications.isEmpty()) listOf(
                    AppNotification(
                        id = "n_preview",
                        title = "Private device preview active",
                        body = "Records stay on this device. Switch to a shared account anytime from Settings.",
                        time = "Just now"
                    )
                ) else state.notifications
            )
        }
        _uiState.update { it.copy(authError = null, currentRoute = GaigsRoute.Overview) }
        showToast("Entered private preview workspace.")
    }

    private suspend fun syncRemoteAccount(token: String) {
        when (val snap = api.fetchAccountSnapshot(token)) {
            is ApiResult.Success -> {
                updatePersisted {
                    it.copy(
                        user = snap.data.user,
                        wallet = snap.data.wallet,
                        transactions = if (snap.data.transactions.isNotEmpty()) snap.data.transactions else it.transactions
                    )
                }
            }
            is ApiResult.Error -> Unit
        }
        refreshRemoteFeedAndProposals()
    }

    fun refreshRemoteFeedAndProposals() {
        viewModelScope.launch {
            val postsRes = api.fetchPosts()
            val propRes = api.fetchProposals()
            updatePersisted { state ->
                val mergedPosts = if (postsRes is ApiResult.Success) {
                    val existingLocal = state.posts.filter { p -> postsRes.data.none { it.id == p.id } }
                    (postsRes.data + existingLocal).take(120)
                } else state.posts
                val mergedProps = if (propRes is ApiResult.Success) {
                    val existingLocal = state.proposals.filter { p -> propRes.data.none { it.id == p.id } }
                    (propRes.data + existingLocal).take(120)
                } else state.proposals
                state.copy(posts = mergedPosts, proposals = mergedProps)
            }
        }
    }

    fun logout() {
        updatePersisted { it.copy(user = null, sessionToken = null) }
        _uiState.update { it.copy(routeHistory = emptyList(), currentRoute = GaigsRoute.Overview) }
    }

    fun eraseLocalWorkspace() {
        viewModelScope.launch {
            repo.clearState()
            _uiState.update { GaigsUiState(isLoading = false, creatorLibrary = it.creatorLibrary) }
            showToast("All local device data erased.")
        }
    }

    // -------------------- NAVIGATION & SCOPE --------------------

    fun setScope(scope: GaigsScope) {
        updatePersisted { it.copy(scope = scope.key) }
    }

    fun navigate(route: GaigsRoute) {
        val current = _uiState.value.currentRoute
        if (current == route) return
        val visitKey = route::class.simpleName.orEmpty().replaceFirstChar { it.lowercase() }
        updatePersisted { state ->
            val count = (state.workspaceVisits[visitKey] ?: 0) + 1
            state.copy(workspaceVisits = state.workspaceVisits + (visitKey to count))
        }
        _uiState.update {
            it.copy(
                currentRoute = route,
                routeHistory = (it.routeHistory + current).takeLast(12)
            )
        }
        if (route == GaigsRoute.MissionDesk && _uiState.value.missionBrief.signals.isEmpty() && !_uiState.value.missionLoading) {
            refreshMissionBrief(false)
        }
        if (route == GaigsRoute.JarvisHub) {
            refreshJarvisHub()
        }
    }

    fun navigateBack(): Boolean {
        val history = _uiState.value.routeHistory
        return if (history.isNotEmpty()) {
            _uiState.update {
                it.copy(currentRoute = history.last(), routeHistory = history.dropLast(1))
            }
            true
        } else if (_uiState.value.currentRoute != GaigsRoute.Overview) {
            _uiState.update { it.copy(currentRoute = GaigsRoute.Overview) }
            true
        } else {
            false
        }
    }

    // -------------------- PROFILE & SETTINGS --------------------

    fun updateProfile(name: String, city: String, country: String, skills: String, bio: String, locationPublic: Boolean) {
        updatePersisted { state ->
            val user = (state.user ?: UserProfile()).copy(
                name = name.trim().ifBlank { state.user?.name.orEmpty() },
                city = city.trim(),
                country = country.trim(),
                skills = skills.trim(),
                bio = bio.trim(),
                locationPublic = locationPublic
            )
            state.copy(user = user)
        }
        showToast("Profile updated.")
    }

    fun setDeviceLocation(lat: Double, lng: Double) {
        // Round to ~100m (3 decimals) for privacy parity with web app
        val approxLat = kotlin.math.round(lat * 1000.0) / 1000.0
        val approxLng = kotlin.math.round(lng * 1000.0) / 1000.0
        updatePersisted { state ->
            val u = (state.user ?: UserProfile()).copy(lat = approxLat, lng = approxLng)
            state.copy(user = u)
        }
        showToast("Approximate device coordinates saved privately (~100 m).")
    }

    fun toggleSampleData(enabled: Boolean) {
        updatePersisted { state ->
            if (!enabled) {
                state.copy(showSampleData = false)
            } else {
                val sampleProposals = if (state.proposals.isEmpty()) listOf(
                    Proposal(
                        id = "sample_water",
                        title = "Community clean-water filtration unit (Sample)",
                        scope = "Society",
                        status = "Voting",
                        deadline = "Sample decision",
                        yes = 684,
                        no = 139,
                        abstain = 12,
                        eligibleCount = 1280,
                        budget = 1850000,
                        summary = "SAMPLE DATA. Install a solar-assisted filtration unit near the community center. Funding releases in three verified milestones.",
                        risk = "Medium",
                        evidenceCount = 12
                    ),
                    Proposal(
                        id = "sample_lights",
                        title = "Repair damaged street lights (Sample)",
                        scope = "City",
                        status = "Discussion",
                        deadline = "Discussion open",
                        budget = 420000,
                        summary = "SAMPLE DATA. Replace damaged lights and publish maintenance responsibility and completion photos.",
                        risk = "Low",
                        evidenceCount = 18
                    )
                ) else state.proposals
                state.copy(showSampleData = true, proposals = sampleProposals)
            }
        }
        showToast(if (enabled) "Sample records enabled (labelled SAMPLE)." else "Sample records preference turned off.")
    }

    // -------------------- ACTION FEED --------------------

    fun setFeedFilter(filter: String) {
        _uiState.update { it.copy(feedFilter = filter) }
    }

    fun setFeedMode(mode: String) {
        _uiState.update { it.copy(feedMode = mode) }
    }

    fun createPost(
        type: String,
        scope: String,
        text: String,
        location: String,
        mediaUri: String = "",
        shareApproxCoords: Boolean = false
    ) {
        val cleanText = text.trim()
        if (cleanText.length < 3) {
            showToast("Write at least a short update before posting.")
            return
        }
        val user = _uiState.value.persisted.user ?: UserProfile(name = "Member")
        val token = _uiState.value.persisted.sessionToken
        val lat = if (shareApproxCoords) user.lat else null
        val lng = if (shareApproxCoords) user.lng else null

        if (isCloudConnected() && token != null) {
            viewModelScope.launch {
                when (val res = api.createRemotePost(token, type, scope, cleanText, location.trim(), lat, lng)) {
                    is ApiResult.Success -> {
                        val r = res.data
                        val newPost = r.post.copy(mediaUri = mediaUri, lat = lat, lng = lng)
                        updatePersisted { st ->
                            st.copy(
                                posts = listOf(newPost) + st.posts,
                                wallet = r.wallet ?: st.wallet
                            )
                        }
                        showToast("Post published to shared GAIGS feed.")
                    }
                    is ApiResult.Error -> {
                        showToast("Cloud post failed (${res.message}); saved to device preview.")
                        saveLocalPost(user, type, scope, cleanText, location, mediaUri, lat, lng)
                    }
                }
            }
        } else {
            saveLocalPost(user, type, scope, cleanText, location, mediaUri, lat, lng)
            showToast("Post saved to your workspace.")
        }
    }

    private fun saveLocalPost(
        user: UserProfile,
        type: String,
        scope: String,
        text: String,
        location: String,
        mediaUri: String,
        lat: Double?,
        lng: Double?
    ) {
        val initials = user.name.split(Regex("\\s+")).take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifBlank { "M" }
        val post = ActionPost(
            id = "post_${UUID.randomUUID().toString().take(8)}",
            authorId = activeUid(),
            name = user.name,
            initials = initials,
            scope = scope,
            time = "Just now",
            type = type,
            text = text,
            media = if (mediaUri.isNotBlank()) "Attached photo/video" else "No media attached",
            mediaUri = mediaUri,
            location = location.trim().ifBlank { user.city },
            lat = lat,
            lng = lng,
            locationPrecision = if (lat != null) "approximately_100m" else "none",
            evidence = if (type.equals("Evidence", true) || mediaUri.isNotBlank()) 1 else 0,
            createdAt = Instant.now().toString()
        )
        updatePersisted { it.copy(posts = listOf(post) + it.posts) }
    }

    fun reactPost(postId: String) {
        updatePersisted { state ->
            state.copy(posts = state.posts.map { p ->
                if (p.id == postId) {
                    val next = SocialLogic.nextReaction(p.reaction)
                    p.copy(reaction = next, reactionCount = if (p.reaction.isBlank()) p.reactionCount + 1 else p.reactionCount)
                } else p
            })
        }
    }

    fun addComment(postId: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val user = _uiState.value.persisted.user ?: return
        val comment = PostComment(
            id = "cmt_${System.currentTimeMillis()}",
            authorId = activeUid(),
            authorName = user.name,
            text = clean,
            createdAt = "Just now"
        )
        updatePersisted { state ->
            state.copy(posts = state.posts.map { p ->
                if (p.id == postId) p.copy(comments = p.comments + comment) else p
            })
        }
    }

    fun toggleSavePost(postId: String) {
        updatePersisted { state ->
            val next = if (postId in state.savedPostIds) state.savedPostIds - postId else state.savedPostIds + postId
            state.copy(savedPostIds = next)
        }
    }

    fun toggleFollow(authorId: String) {
        updatePersisted { state ->
            val next = if (authorId in state.followingAuthorIds) state.followingAuthorIds - authorId else state.followingAuthorIds + authorId
            state.copy(followingAuthorIds = next)
        }
    }

    fun reportPost(postId: String, reason: String) {
        val report = ContentReport(
            id = "rep_${UUID.randomUUID().toString().take(8)}",
            postId = postId,
            communityId = _uiState.value.persisted.communities.firstOrNull()?.id.orEmpty(),
            reporterId = activeUid(),
            reason = reason.trim().ifBlank { "Community review requested" },
            createdAt = Instant.now().toString()
        )
        updatePersisted { state ->
            state.copy(
                contentReports = listOf(report) + state.contentReports,
                hiddenPostIds = state.hiddenPostIds + postId
            )
        }
        showToast("Content report logged for society moderation review.")
    }

    // -------------------- GOVERNANCE --------------------

    fun createProposal(title: String, ruleKey: String, scope: String, summary: String, evidence: String, budget: Long) {
        if (title.trim().length < 5 || summary.trim().length < 20 || evidence.trim().length < 5) {
            showToast("Provide a clear title (5+ chars), detailed plan (20+ chars), and evidence summary.")
            return
        }
        val token = _uiState.value.persisted.sessionToken
        if (isCloudConnected() && token != null) {
            viewModelScope.launch {
                when (val res = api.createRemoteProposal(token, title.trim(), scope, summary.trim(), evidence.trim(), budget.coerceAtLeast(0L))) {
                    is ApiResult.Success -> {
                        updatePersisted { it.copy(proposals = listOf(res.data) + it.proposals) }
                        showToast("Proposal submitted to shared GAIGS governance.")
                    }
                    is ApiResult.Error -> {
                        showToast(res.message)
                    }
                }
            }
        } else {
            val rule = GovernanceLogic.ruleFor(ruleKey)
            val id = "prop_${UUID.randomUUID().toString().take(8)}"
            val prop = Proposal(
                id = id,
                title = title.trim(),
                scope = scope,
                scopeId = when (scope.lowercase()) {
                    "city" -> _uiState.value.persisted.user?.city ?: "city"
                    "country" -> _uiState.value.persisted.user?.country ?: "country"
                    "society" -> _uiState.value.persisted.currentCommunityName
                    else -> "global"
                },
                ruleKey = rule.key,
                status = "voting", // Interactive preview opens immediately so user can test ballot receipt flow
                summary = summary.trim(),
                evidenceSummary = evidence.trim(),
                budget = budget.coerceAtLeast(0L),
                evidenceCount = 1,
                deadline = "Voting open · ${rule.votingHours}h rule",
                createdBy = activeUid(),
                createdAt = Instant.now().toString()
            )
            updatePersisted { it.copy(proposals = listOf(prop) + it.proposals) }
            showToast("Proposal opened in your private workspace.")
        }
    }

    fun castVote(proposalId: String, choice: String) {
        val state = _uiState.value.persisted
        val prop = state.proposals.firstOrNull { it.id == proposalId } ?: return
        if (state.votes.containsKey(proposalId)) {
            showToast("This account already recorded a ballot receipt for this proposal.")
            return
        }
        val check = GovernanceLogic.validateVote(
            voterId = activeUid(),
            choice = choice,
            status = prop.status,
            isEligible = true,
            closesAtMillis = prop.closesAt?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
        )
        if (!check.valid) {
            showToast(check.reason)
            return
        }
        val token = state.sessionToken
        if (isCloudConnected() && token != null) {
            viewModelScope.launch {
                when (val res = api.castRemoteVote(token, proposalId, choice)) {
                    is ApiResult.Success -> {
                        val r = res.data
                        val receipt = GovernanceBallotReceipt(
                            id = "ballot_${UUID.randomUUID().toString().take(8)}",
                            proposalId = proposalId,
                            voterId = activeUid(),
                            choice = choice,
                            createdAt = Instant.now().toString(),
                            previousHash = state.ballotReceipts.lastOrNull()?.hash,
                            hash = r.receipt,
                            rulesVersion = GovernanceLogic.VERSION,
                            mode = "sites_shared"
                        )
                        updatePersisted { st ->
                            st.copy(
                                votes = st.votes + (proposalId to choice),
                                ballotReceipts = st.ballotReceipts + receipt,
                                proposals = st.proposals.map { p ->
                                    if (p.id == proposalId) p.copy(
                                        yes = r.yes,
                                        no = r.no,
                                        abstain = r.abstain,
                                        status = r.status,
                                        projectWalletId = r.projectWalletId
                                    ) else p
                                }
                            )
                        }
                        _uiState.update { it.copy(latestBallotReceipt = receipt) }
                    }
                    is ApiResult.Error -> showToast(res.message)
                }
            }
        } else {
            val prev = state.ballotReceipts.lastOrNull()?.hash
            val created = Instant.now().toString()
            val ballotId = "ballot_${UUID.randomUUID().toString().take(8)}"
            val hash = HashChain.sha256("$ballotId|$proposalId|${activeUid()}|$choice|$created|$prev")
            val receipt = GovernanceBallotReceipt(
                id = ballotId,
                proposalId = proposalId,
                voterId = activeUid(),
                choice = choice,
                createdAt = created,
                previousHash = prev,
                hash = hash,
                rulesVersion = GovernanceLogic.VERSION,
                mode = "offline_sandbox"
            )
            updatePersisted { st ->
                st.copy(
                    votes = st.votes + (proposalId to choice),
                    ballotReceipts = st.ballotReceipts + receipt,
                    proposals = st.proposals.map { p ->
                        if (p.id == proposalId) {
                            when (choice.lowercase()) {
                                "yes" -> p.copy(yes = p.yes + 1)
                                "no" -> p.copy(no = p.no + 1)
                                else -> p.copy(abstain = p.abstain + 1)
                            }
                        } else p
                    }
                )
            }
            _uiState.update { it.copy(latestBallotReceipt = receipt) }
        }
    }

    // -------------------- PROJECTS & PROOF --------------------

    fun createProjectFromProposal(proposalId: String, name: String, budget: Long, milestonesText: String, team: String) {
        val prop = _uiState.value.persisted.proposals.firstOrNull {
            it.id == proposalId && GovernanceLogic.normalizeStatus(it.status) == "approved"
        } ?: run {
            showToast("An approved proposal is required.")
            return
        }
        val projectId = "project_${UUID.randomUUID().toString().take(8)}"
        val uid = activeUid()
        val milestones = milestonesText.lines().map { it.trim() }.filter { it.isNotEmpty() }.mapIndexed { idx, line ->
            val parts = line.split('|')
            ProjectMilestone(
                id = "${projectId}_m${idx + 1}",
                title = parts[0].trim(),
                amount = parts.getOrNull(1)?.trim()?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                status = "planned",
                createdBy = uid
            )
        }
        if (milestones.sumOf { it.amount } > budget) {
            showToast("Milestone amounts cannot exceed the project funding target.")
            return
        }
        val project = CivicProject(
            id = projectId,
            proposalId = prop.id,
            name = name.trim().ifBlank { prop.title },
            budget = budget.coerceAtLeast(0L),
            milestones = milestones,
            team = team.trim(),
            createdBy = uid,
            scope = prop.scope.lowercase(),
            scopeId = prop.scopeId,
            status = "active",
            createdAt = Instant.now().toString()
        )
        updatePersisted { it.copy(projects = listOf(project) + it.projects) }
        showToast("Project linked to approved proposal.")
    }

    fun submitMilestoneProof(projectId: String, milestoneId: String, summary: String, providerId: String, evidenceName: String) {
        if (summary.isBlank() || providerId.isBlank()) {
            showToast("Evidence summary and provider account ID are required.")
            return
        }
        val hash = "sha256:${HashChain.sha256("$projectId|$milestoneId|$providerId|$summary|$evidenceName")}"
        updatePersisted { state ->
            state.copy(projects = state.projects.map { proj ->
                if (proj.id == projectId) {
                    proj.copy(milestones = proj.milestones.map { m ->
                        if (m.id == milestoneId) {
                            m.copy(
                                status = "verification",
                                evidenceHash = hash,
                                evidenceSummary = summary.trim(),
                                evidenceName = evidenceName.ifBlank { "Recorded evidence" },
                                providerId = providerId.trim(),
                                evidenceSubmittedBy = activeUid(),
                                evidenceSubmittedAt = Instant.now().toString()
                            )
                        } else m
                    })
                } else proj
            })
        }
        showToast("Milestone evidence hashed and queued for independent verification.")
    }

    fun verifyMilestone(projectId: String, milestoneId: String, note: String) {
        val uid = activeUid()
        val project = _uiState.value.persisted.projects.firstOrNull { it.id == projectId } ?: return
        val milestone = project.milestones.firstOrNull { it.id == milestoneId } ?: return
        if (milestone.evidenceHash.isNullOrBlank()) {
            showToast("Evidence must be submitted first.")
            return
        }
        if (uid == milestone.providerId || uid == milestone.createdBy) {
            showToast("Provider or milestone creator cannot be the independent verifier.")
            return
        }
        updatePersisted { state ->
            state.copy(projects = state.projects.map { proj ->
                if (proj.id == projectId) {
                    proj.copy(milestones = proj.milestones.map { m ->
                        if (m.id == milestoneId) m.copy(verifierId = uid, verificationNote = note.trim(), verifiedAt = Instant.now().toString())
                        else m
                    })
                } else proj
            })
        }
        showToast("Independent verification recorded.")
    }

    fun requestMilestoneReleaseVote(projectId: String, milestoneId: String) {
        val project = _uiState.value.persisted.projects.firstOrNull { it.id == projectId } ?: return
        val milestone = project.milestones.firstOrNull { it.id == milestoneId } ?: return
        val check = ProjectLogic.releaseEligibility(
            projectStatus = project.status,
            milestone = milestone,
            approval = ProjectLogic.ReleaseApproval("pending", milestone.id, false)
        )
        val blockers = check.reasons.filter {
            it != "A passed release decision is required." && it != "Release decision does not match this milestone."
        }
        if (blockers.isNotEmpty()) {
            showToast(blockers.first())
            return
        }
        val proposal = Proposal(
            id = "prop_${UUID.randomUUID().toString().take(8)}",
            title = "Release milestone: ${project.name} — ${milestone.title}",
            scope = project.scope,
            scopeId = project.scopeId,
            ruleKey = "standard",
            status = "voting",
            summary = "Review evidence ${milestone.evidenceHash}. If approved, request release of ${milestone.amount} PKR to provider ${milestone.providerId}.",
            budget = milestone.amount,
            evidenceCount = 1,
            projectId = project.id,
            milestoneId = milestone.id,
            decisionType = "milestone_release",
            createdBy = activeUid(),
            createdAt = Instant.now().toString()
        )
        updatePersisted { it.copy(proposals = listOf(proposal) + it.proposals) }
        navigate(GaigsRoute.Governance)
        showToast("Release decision opened in Governance; no funds moved.")
    }

    fun createContributionIntent(projectId: String, amount: Long, visibility: String) {
        runCatching {
            ProjectLogic.contributionDraft(amount, projectId, activeUid(), visibility)
        }.onSuccess { draft ->
            updatePersisted { it.copy(projectContributions = listOf(draft) + it.projectContributions) }
            showToast("Contribution intent saved (awaiting regulated settlement; no money moved).")
        }.onFailure {
            showToast(it.message ?: "Enter a valid positive amount.")
        }
    }

    // -------------------- WALLET & LEDGER --------------------

    fun transferCredits(recipientWalletId: String, amount: Long, purpose: String) {
        val cleanRecipient = recipientWalletId.trim().uppercase()
        val cleanPurpose = purpose.trim()
        if (cleanRecipient.isEmpty() || amount <= 0L || cleanPurpose.length < 3) {
            showToast("Enter recipient wallet ID, positive GCR amount, and purpose.")
            return
        }
        val token = _uiState.value.persisted.sessionToken
        if (isCloudConnected() && token != null) {
            viewModelScope.launch {
                when (val res = api.transferRemoteCredits(token, cleanRecipient, amount, cleanPurpose)) {
                    is ApiResult.Success -> {
                        val r = res.data
                        val tx = LedgerTransaction(
                            id = r.transferId,
                            date = todayShort(),
                            type = "transfer",
                            desc = "To $cleanRecipient: $cleanPurpose",
                            amount = -amount,
                            direction = "debit",
                            proof = "SHA-256 ${HashChain.shortHash(r.receipt, 14)}",
                            status = "recorded",
                            entryHash = r.receipt,
                            currency = "GCR",
                            createdAtMillis = System.currentTimeMillis()
                        )
                        updatePersisted { st ->
                            st.copy(
                                wallet = r.wallet ?: st.wallet,
                                transactions = listOf(tx) + st.transactions
                            )
                        }
                        showToast("GCR transfer recorded with SHA-256 receipt.")
                    }
                    is ApiResult.Error -> showToast(res.message)
                }
            }
        } else {
            val prev = _uiState.value.persisted.transactions.firstOrNull()?.entryHash?.ifBlank { HashChain.ZERO_HASH }
                ?: HashChain.ZERO_HASH
            val txId = "led_${UUID.randomUUID().toString().take(8)}"
            val nowMs = System.currentTimeMillis()
            val entryHash = HashChain.sha256("$txId|${_uiState.value.persisted.wallet.id}|debit|$amount|draft|$cleanRecipient|$cleanPurpose|$prev|$nowMs")
            val tx = LedgerTransaction(
                id = txId,
                date = todayShort(),
                type = "Draft transfer",
                desc = "To $cleanRecipient: $cleanPurpose",
                amount = -amount,
                direction = "debit",
                proof = "Awaiting settlement · ${HashChain.shortHash(entryHash, 10)}",
                status = "draft",
                previousHash = prev,
                entryHash = entryHash,
                currency = "GCR",
                createdAtMillis = nowMs
            )
            updatePersisted { it.copy(transactions = listOf(tx) + it.transactions) }
            showToast("Transfer draft saved locally; no money moved.")
        }
    }

    fun verifyLedger() {
        val token = _uiState.value.persisted.sessionToken
        if (isCloudConnected() && token != null) {
            viewModelScope.launch {
                when (val res = api.verifyRemoteLedger(token)) {
                    is ApiResult.Success -> _uiState.update { it.copy(ledgerVerifyResult = res.data) }
                    is ApiResult.Error -> showToast(res.message)
                }
            }
        } else {
            val txs = _uiState.value.persisted.transactions
            val head = txs.firstOrNull()?.entryHash?.ifBlank { HashChain.ZERO_HASH } ?: HashChain.ZERO_HASH
            _uiState.update {
                it.copy(
                    ledgerVerifyResult = LedgerVerifyResult(
                        valid = txs.isNotEmpty(),
                        checked = txs.size,
                        headHash = head,
                        notice = "Preview records stay on this device and are not anchored to a shared or public blockchain ledger."
                    )
                )
            }
        }
    }

    // -------------------- SERVICES MARKETPLACE --------------------

    fun saveSkillProfile(title: String, coverage: String, rate: String, description: String) {
        val user = _uiState.value.persisted.user ?: return
        val profile = ServiceSkillProfile(
            uid = activeUid(),
            title = title.trim(),
            coverage = coverage,
            rate = rate.trim(),
            description = description.trim(),
            city = user.city,
            country = user.country,
            updatedAt = Instant.now().toString()
        )
        updatePersisted { it.copy(serviceProfile = profile) }
        showToast("Skill profile saved.")
    }

    fun publishServiceRequest(title: String, description: String, budgetPkr: Long, scope: String) {
        val user = _uiState.value.persisted.user ?: return
        runCatching {
            MarketplaceLogic.validateRequest(
                ServiceRequest(
                    id = "service_${UUID.randomUUID().toString().take(8)}",
                    createdBy = activeUid(),
                    requesterName = user.name,
                    title = title,
                    description = description,
                    budgetMinor = budgetPkr * 100L,
                    scope = scope,
                    scopeId = if (scope == "city") user.city else "global",
                    city = user.city,
                    status = "open",
                    createdAt = Instant.now().toString()
                )
            )
        }.onSuccess { validated ->
            updatePersisted { it.copy(serviceRequests = listOf(validated) + it.serviceRequests) }
            showToast("Service request published.")
        }.onFailure {
            showToast(it.message ?: "Invalid service request.")
        }
    }

    fun submitServiceOffer(requestId: String, amountPkr: Long, estimatedDays: Int, message: String) {
        val user = _uiState.value.persisted.user ?: return
        runCatching {
            MarketplaceLogic.validateOffer(
                ServiceOffer(
                    id = "offer_${UUID.randomUUID().toString().take(8)}",
                    requestId = requestId,
                    providerId = activeUid(),
                    providerName = user.name,
                    amountMinor = amountPkr * 100L,
                    estimatedDays = estimatedDays,
                    message = message,
                    createdAt = Instant.now().toString()
                )
            )
        }.onSuccess { validated ->
            updatePersisted { it.copy(serviceOffers = listOf(validated) + it.serviceOffers) }
            showToast("Offer submitted; no money reserved.")
        }.onFailure {
            showToast(it.message ?: "Invalid offer.")
        }
    }

    fun selectServiceOffer(requestId: String, offerId: String) {
        val st = _uiState.value.persisted
        val req = st.serviceRequests.firstOrNull { it.id == requestId } ?: return
        val offer = st.serviceOffers.firstOrNull { it.id == offerId } ?: return
        val order = ServiceOrder(
            id = "order_${req.id}",
            requestId = req.id,
            title = req.title,
            requesterId = req.createdBy,
            requesterName = req.requesterName,
            providerId = offer.providerId,
            providerName = offer.providerName,
            amountMinor = offer.amountMinor,
            status = "selected",
            createdAt = Instant.now().toString()
        )
        updatePersisted { state ->
            state.copy(
                serviceRequests = state.serviceRequests.map {
                    if (it.id == req.id) it.copy(status = "offer_selected", selectedOfferId = offer.id) else it
                },
                serviceOrders = listOf(order) + state.serviceOrders
            )
        }
        showToast("Offer selected. No escrow or payment was created.")
    }

    fun advanceOrder(orderId: String, action: String, note: String = "") {
        val next = when (action) {
            "start" -> "in_progress"
            "submit" -> "submitted"
            "complete" -> "completed"
            "dispute" -> "disputed"
            else -> return
        }
        val order = _uiState.value.persisted.serviceOrders.firstOrNull { it.id == orderId } ?: return
        if (!MarketplaceLogic.canTransition(order.status, next)) {
            showToast("That order transition is not allowed.")
            return
        }
        updatePersisted { state ->
            state.copy(serviceOrders = state.serviceOrders.map { o ->
                if (o.id == orderId) {
                    o.copy(
                        status = next,
                        proofNote = if (action == "submit") note.trim() else o.proofNote,
                        disputeReason = if (action == "dispute") note.trim() else o.disputeReason,
                        updatedAt = Instant.now().toString()
                    )
                } else o
            })
        }
        showToast("Order moved to ${next.replace('_', ' ')}.")
    }

    // -------------------- COMMUNITIES, ADMIN & CONSTITUTION --------------------

    fun registerCommunity(name: String, location: String, purpose: String, level: String, shareCenter: Boolean) {
        if (name.trim().length < 3 || location.trim().length < 2) {
            showToast("Community name and location are required.")
            return
        }
        val user = _uiState.value.persisted.user ?: UserProfile(name = "Member")
        val id = "society_${UUID.randomUUID().toString().take(8)}"
        val uid = activeUid()
        val community = Community(
            id = id,
            name = name.trim().take(120),
            location = location.trim().take(160),
            purpose = purpose.trim().take(1000),
            level = level,
            ownerId = uid,
            createdBy = uid,
            role = "admin",
            status = "active",
            members = 1,
            city = user.city,
            country = user.country,
            lat = if (shareCenter) user.lat else null,
            lng = if (shareCenter) user.lng else null,
            createdAt = Instant.now().toString()
        )
        val member = CommunityMember(id, uid, user.name, "admin", "active", "Today")
        val audit = CommunityAuditLog(
            id = "aud_${UUID.randomUUID().toString().take(8)}",
            communityId = id,
            action = "Society registered",
            subjectId = id,
            details = location.trim(),
            actorId = uid,
            actorName = user.name,
            createdAt = Instant.now().toString()
        )
        updatePersisted { state ->
            state.copy(
                currentCommunityName = community.name,
                communities = listOf(community) + state.communities,
                communityMembers = listOf(member) + state.communityMembers,
                communityAudits = listOf(audit) + state.communityAudits
            )
        }
        navigate(GaigsRoute.CommunityAdmin)
        showToast("Society registered; administration workspace opened.")
    }

    fun requestJoinCommunity(communityId: String, residenceStatus: String, area: String, evidenceRef: String) {
        val st = _uiState.value.persisted
        val community = st.communities.firstOrNull { it.id == communityId } ?: return
        val req = MembershipRequest(
            id = "mem_${UUID.randomUUID().toString().take(8)}",
            communityId = community.id,
            communityName = community.name,
            userId = activeUid(),
            userName = st.user?.name ?: "Applicant",
            residenceStatus = residenceStatus,
            area = area.trim(),
            evidenceRef = evidenceRef.trim(),
            status = "pending",
            createdAt = Instant.now().toString()
        )
        updatePersisted { it.copy(membershipRequests = listOf(req) + it.membershipRequests) }
        showToast("Private join request sent for society review.")
    }

    fun reviewMembership(requestId: String, decision: String, reason: String) {
        val st = _uiState.value.persisted
        val req = st.membershipRequests.firstOrNull { it.id == requestId } ?: return
        runCatching {
            CommunityLogic.reviewRequest(req, decision, reason, activeUid())
        }.onSuccess { updated ->
            val audit = CommunityAuditLog(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                communityId = req.communityId,
                action = "Membership $decision",
                subjectId = req.userId,
                details = updated.reviewReason.ifBlank { "Evidence reviewed" },
                actorId = activeUid(),
                actorName = st.user?.name ?: "Administrator",
                createdAt = Instant.now().toString()
            )
            updatePersisted { state ->
                val newMembers = if (updated.status == "active") {
                    state.communityMembers + CommunityMember(
                        communityId = req.communityId,
                        userId = req.userId,
                        userName = req.userName,
                        role = "member",
                        status = "active",
                        joinedAt = todayShort()
                    )
                } else state.communityMembers
                state.copy(
                    membershipRequests = state.membershipRequests.map { if (it.id == requestId) updated else it },
                    communityMembers = newMembers,
                    communityAudits = listOf(audit) + state.communityAudits
                )
            }
            showToast("Membership $decision.")
        }.onFailure {
            showToast(it.message ?: "Review failed.")
        }
    }

    fun changeMemberRole(communityId: String, userId: String, role: String) {
        if (!CommunityLogic.validRole(role)) return
        val audit = CommunityAuditLog(
            id = "aud_${UUID.randomUUID().toString().take(8)}",
            communityId = communityId,
            action = "Member role changed",
            subjectId = userId,
            details = "Role set to $role",
            actorId = activeUid(),
            actorName = _uiState.value.persisted.user?.name ?: "Administrator",
            createdAt = Instant.now().toString()
        )
        updatePersisted { state ->
            state.copy(
                communityMembers = state.communityMembers.map { m ->
                    if (m.communityId == communityId && m.userId == userId) m.copy(role = role) else m
                },
                communityAudits = listOf(audit) + state.communityAudits
            )
        }
        showToast("Member role updated to $role.")
    }

    fun resolveContentReport(reportId: String, resolution: String) {
        val audit = CommunityAuditLog(
            id = "aud_${UUID.randomUUID().toString().take(8)}",
            communityId = _uiState.value.persisted.communities.firstOrNull()?.id.orEmpty(),
            action = "Moderation report resolved",
            subjectId = reportId,
            details = resolution,
            actorId = activeUid(),
            actorName = _uiState.value.persisted.user?.name ?: "Moderator",
            createdAt = Instant.now().toString()
        )
        updatePersisted { state ->
            state.copy(
                contentReports = state.contentReports.map {
                    if (it.id == reportId) it.copy(status = resolution, resolvedBy = activeUid()) else it
                },
                communityAudits = listOf(audit) + state.communityAudits
            )
        }
        showToast("Report marked $resolution.")
    }

    fun startFormationPetition(name: String, area: String, center: String, purpose: String, evidenceRef: String) {
        if (name.isBlank() || area.isBlank() || center.isBlank() || evidenceRef.isBlank()) {
            showToast("Complete all petition fields.")
            return
        }
        val uid = activeUid()
        val petition = SocietyPetition(
            id = "pet_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            area = area.trim(),
            center = center.trim(),
            purpose = purpose.trim(),
            createdBy = uid,
            founders = listOf(
                FounderClaim(
                    memberId = uid,
                    residenceEvidenceRef = evidenceRef.trim(),
                    residenceVerified = true,
                    inBoundary = true,
                    joinedAt = Instant.now().toString()
                )
            ),
            createdAt = Instant.now().toString()
        )
        updatePersisted { it.copy(societyPetitions = listOf(petition) + it.societyPetitions) }
        showToast("Formation petition created on this device.")
    }

    fun joinFormationPetition(petitionId: String, evidenceRef: String) {
        val uid = activeUid()
        updatePersisted { state ->
            state.copy(societyPetitions = state.societyPetitions.map { p ->
                if (p.id == petitionId && p.founders.none { it.memberId == uid }) {
                    p.copy(
                        founders = p.founders + FounderClaim(
                            memberId = uid,
                            residenceEvidenceRef = evidenceRef.trim(),
                            residenceVerified = true,
                            inBoundary = true,
                            joinedAt = Instant.now().toString()
                        )
                    )
                } else p
            })
        }
        showToast("Joined society formation petition.")
    }

    // -------------------- HYBRID MESSAGING --------------------

    fun sendPrivateMessage(recipientName: String, text: String, kind: String = "text") {
        val clean = text.trim()
        val target = recipientName.trim()
        if (clean.isEmpty() || target.isEmpty()) return
        val uid = activeUid()
        val myName = _uiState.value.persisted.user?.name ?: "Me"
        val recipientId = "peer_${HashChain.sha256(target.lowercase()).take(8)}"
        val convId = "dm_${HashChain.sha256(listOf(uid, recipientId).sorted().joinToString("|")).take(16)}"
        val prev = _uiState.value.persisted.privateMessages.lastOrNull { it.conversationId == convId }?.receipt ?: HashChain.ZERO_HASH
        val id = "msg_${UUID.randomUUID().toString().take(8)}"
        val created = Instant.now().toString()
        val receipt = HashChain.sha256("$id|$convId|$uid|$recipientId|$kind|$clean|$prev|$created")
        val msg = PrivateMessage(
            id = id,
            conversationId = convId,
            senderId = uid,
            senderName = myName,
            recipientId = recipientId,
            recipientName = target,
            kind = kind,
            text = clean,
            status = "delivered",
            previousHash = prev,
            receipt = receipt,
            createdAt = created
        )
        updatePersisted { it.copy(privateMessages = it.privateMessages + msg) }
    }

    fun sendRoomMessage(roomType: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val token = _uiState.value.persisted.sessionToken
        if (isCloudConnected() && token != null && roomType in listOf("city", "country", "global")) {
            viewModelScope.launch {
                when (val res = api.postRoomMessage(token, roomType, clean)) {
                    is ApiResult.Success -> {
                        updatePersisted { it.copy(roomMessages = it.roomMessages + res.data) }
                    }
                    is ApiResult.Error -> showToast(res.message)
                }
            }
        } else {
            val user = _uiState.value.persisted.user ?: UserProfile(name = "Member")
            val roomKey = when (roomType) {
                "city" -> "${user.country}:${user.city}"
                "country" -> user.country
                "society" -> _uiState.value.persisted.currentCommunityName
                else -> "global"
            }
            val prev = _uiState.value.persisted.roomMessages.lastOrNull { it.roomType == roomType }?.receipt ?: HashChain.ZERO_HASH
            val id = "room_${UUID.randomUUID().toString().take(8)}"
            val created = Instant.now().toString()
            val receipt = HashChain.sha256("$id|$roomType|$roomKey|${activeUid()}|$clean|$prev|$created")
            val msg = PublicRoomMessage(
                id = id,
                roomType = roomType,
                roomKey = roomKey,
                senderId = activeUid(),
                senderName = user.name,
                text = clean,
                previousHash = prev,
                receipt = receipt,
                createdAt = created
            )
            updatePersisted { it.copy(roomMessages = it.roomMessages + msg) }
        }
    }

    // -------------------- PERSONAL JARVIS & MISSION DESK --------------------

    fun refreshMissionBrief(force: Boolean = false) {
        if (_uiState.value.missionLoading) return
        if (!force && _uiState.value.missionBrief.signals.isNotEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(missionLoading = true) }
            val hubUrl = _uiState.value.persisted.jarvisPreferences.bridgeUrl
            when (val res = api.fetchMissionBrief(hubUrl)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(missionLoading = false, missionBrief = res.data)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(
                        missionLoading = false,
                        missionBrief = it.missionBrief.copy(error = res.message)
                    )
                }
            }
        }
    }

    fun refreshJarvisHub() {
        val telemetry = readDeviceTelemetry()
        _uiState.update { it.copy(jarvisChecking = true, deviceTelemetry = telemetry) }
        viewModelScope.launch {
            val prefs = _uiState.value.persisted.jarvisPreferences
            val baseline = buildBaselineAgents(telemetry.networkAvailable)
            when (val res = api.fetchAgentHub(prefs.bridgeUrl)) {
                is ApiResult.Success -> {
                    val map = baseline.associateBy { it.id }.toMutableMap()
                    res.data.second.forEach { map[it.id] = it }
                    _uiState.update {
                        it.copy(
                            jarvisChecking = false,
                            jarvisAgents = map.values.toList(),
                            jarvisAgentMessage = res.data.first
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            jarvisChecking = false,
                            jarvisAgents = baseline,
                            jarvisAgentMessage = "Personal Android JARVIS is active. External bridge status: ${res.message}"
                        )
                    }
                }
            }
        }
        refreshMissionBrief(false)
    }

    fun saveEncryptedMemory(text: String, kind: String = "preference", tags: List<String> = listOf("user-approved")) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val (cipher, iv) = HashChain.encryptLocalVault(clean)
        val record = JarvisMemoryRecord(
            id = "mem_${UUID.randomUUID().toString().take(8)}",
            kind = kind,
            encryptedPayloadBase64 = cipher,
            ivBase64 = iv,
            tags = tags,
            createdAt = Instant.now().toString()
        )
        updatePersisted { it.copy(jarvisMemories = listOf(record) + it.jarvisMemories) }
        showToast("Encrypted memory saved only on this device.")
    }

    fun decryptMemory(record: JarvisMemoryRecord): String =
        HashChain.decryptLocalVault(record.encryptedPayloadBase64, record.ivBase64)

    fun clearJarvisMemories() {
        updatePersisted { it.copy(jarvisMemories = emptyList()) }
        showToast("Local encrypted JARVIS memories erased.")
    }

    fun updateJarvisPreferences(transform: (JarvisPreferences) -> JarvisPreferences) {
        updatePersisted { it.copy(jarvisPreferences = transform(it.jarvisPreferences)) }
        showToast("JARVIS preference updated.")
    }

    fun askJarvis(promptRaw: String) {
        val prompt = promptRaw.trim()
        if (prompt.isEmpty()) return
        val userMsg = JarvisChatMessage("u_${System.currentTimeMillis()}", true, prompt, timestamp = nowLabel())
        _uiState.update { it.copy(jarvisChat = it.jarvisChat + userMsg) }

        val prefs = _uiState.value.persisted.jarvisPreferences
        if (prefs.rememberPrompts) {
            saveEncryptedMemory(prompt, kind = "prompt", tags = listOf(_uiState.value.persisted.scope))
        }

        // 1. Local memory inspection intent
        if (Regex("what do you (remember|know)|show my memor", RegexOption.IGNORE_CASE).containsMatchIn(prompt)) {
            val memories = _uiState.value.persisted.jarvisMemories.take(5).map { decryptMemory(it) }
            val reply = if (memories.isEmpty()) {
                "I do not have any saved private memories yet."
            } else {
                "I have ${_uiState.value.persisted.jarvisMemories.size} encrypted device memories. Recent: ${memories.joinToString("; ")}."
            }
            appendJarvisReply(reply, "Encrypted local vault · read-only")
            return
        }

        // 2. Device status intent
        if (Regex("battery|charging|internet|network|device status", RegexOption.IGNORE_CASE).containsMatchIn(prompt)) {
            val t = readDeviceTelemetry()
            val bat = if (t.batteryPercent >= 0) "${t.batteryPercent}%${if (t.charging) " and charging" else ""}" else "unavailable"
            appendJarvisReply(
                "Device telemetry (${t.deviceModel}): battery $bat; network ${if (t.networkAvailable) "connected" else "offline"}.",
                "Local device telemetry"
            )
            return
        }

        // 3. Local route & draft intents
        val lower = prompt.lowercase()
        val routeMatch: Pair<GaigsRoute, String>? = when {
            Regex("(open|show|go to).*(wallet|treasury|account)").containsMatchIn(lower) ->
                GaigsRoute.Treasury to "Opening your wallet and tamper-evident ledger."
            Regex("(open|show|go to).*(map|nearby|location)").containsMatchIn(lower) ->
                GaigsRoute.Map to "Opening the community and action map."
            Regex("(open|show|go to).*(vote|voting|governance|proposal)").containsMatchIn(lower) ->
                GaigsRoute.Governance to "Opening governed discussions and eligible votes."
            Regex("(open|show|go to).*(community|society)").containsMatchIn(lower) ->
                GaigsRoute.Communities to "Opening nearby communities."
            Regex("(open|show|go to).*(job|service|work|market)").containsMatchIn(lower) ->
                GaigsRoute.Services to "Opening skill and service matches."
            Regex("(open|show|go to).*(game|science|humanity lab)").containsMatchIn(lower) ->
                GaigsRoute.HumanityLab to "Opening the Humanity Lab."
            Regex("(open|show|go to).*(admin|operations|authority|roles)").containsMatchIn(lower) ->
                GaigsRoute.Operations to "Opening verified roles and operations."
            Regex("(open|show|go to).*(mission|brief)").containsMatchIn(lower) ->
                GaigsRoute.MissionDesk to "Opening the JARVIS Mission Desk."
            Regex("(open|show|go to).*(video|feed)").containsMatchIn(lower) ->
                GaigsRoute.VideoFeed to "Opening the Humanity Video Feed."
            else -> null
        }
        if (routeMatch != null) {
            navigate(routeMatch.first)
            appendJarvisReply(routeMatch.second, "Navigation · user controlled")
            return
        }
        if (Regex("(create|write|draft).*(post|problem report)").containsMatchIn(lower)) {
            openPostDraft(title = "Draft from JARVIS", text = prompt)
            appendJarvisReply("I opened a post draft. Review scope and wording before publishing.", "Draft assistant")
            return
        }
        if (Regex("(create|write|draft).*proposal").containsMatchIn(lower)) {
            openProposalDraft(title = prompt.take(90))
            appendJarvisReply("I opened a governed proposal draft. Add evidence before submitting.", "Draft assistant")
            return
        }

        // 4. Remote JARVIS explainer proxy with honest offline fallback
        viewModelScope.launch {
            val user = _uiState.value.persisted.user
            val ctx = JSONObject()
                .put("city", user?.city.orEmpty())
                .put("country", user?.country.orEmpty())
                .put("view", _uiState.value.currentRoute::class.simpleName.orEmpty())
                .put("scope", _uiState.value.persisted.scope)
            if (prefs.useCommunityContext) ctx.put("community", _uiState.value.persisted.currentCommunityName)
            if (prefs.useSkillsContext) ctx.put("skills", user?.skills.orEmpty())

            when (val res = api.askJarvisRemote(prefs.bridgeUrl, prompt, _uiState.value.persisted.scope, ctx)) {
                is ApiResult.Success -> appendJarvisReply(
                    res.data.first,
                    "Connected intelligence · human approval required",
                    res.data.second
                )
                is ApiResult.Error -> appendJarvisReply(
                    "${offlineJarvisAnswer(prompt)} (Server note: ${res.message})",
                    "Offline fallback · local assistance"
                )
            }
        }
    }

    private fun appendJarvisReply(text: String, mode: String, auditId: String? = null) {
        val msg = JarvisChatMessage("a_${System.currentTimeMillis()}", false, text, auditId, nowLabel())
        _uiState.update { it.copy(jarvisChat = it.jarvisChat + msg, jarvisModeLabel = mode) }
    }

    private fun offlineJarvisAnswer(prompt: String): String {
        val p = prompt.lowercase()
        return when {
            "proposal" in p || "vote" in p ->
                "Offline JARVIS can help structure arguments and evidence, while shared tallies come from the connected server. Open Governance to inspect local or synced records."
            "fund" in p || "wallet" in p || "gcr" in p ->
                "Open Wallet to check your current mode. I never submit transfers or describe preview drafts as money moved."
            "work" in p || "service" in p ->
                "Open Work & Services to compare declared skills and match scores. Exact home coordinates stay private."
            else ->
                "I am in local assistance mode. Ask me to open any workspace, check battery/network, inspect encrypted memories, or draft a post or proposal."
        }
    }

    // -------------------- SECONDARY WORKSPACES --------------------

    fun submitEmergencyIncident(
        title: String,
        severity: String,
        scope: String,
        location: String,
        description: String,
        evidenceName: String,
        evidenceUri: String
    ) {
        if (title.isBlank() || description.isBlank()) {
            showToast("Title and incident description are required.")
            return
        }
        val user = _uiState.value.persisted.user ?: return
        val incident = EmergencyIncident(
            id = "emg_${UUID.randomUUID().toString().take(8)}",
            title = title.trim(),
            severity = severity,
            scope = scope,
            scopeId = if (scope == "city") user.city else if (scope == "country") user.country else "global",
            locationLabel = location.trim(),
            description = description.trim(),
            evidenceName = evidenceName.ifBlank { "Field attachment" },
            evidenceUri = evidenceUri,
            createdBy = activeUid(),
            status = "reported",
            createdAt = Instant.now().toString()
        )
        updatePersisted { it.copy(emergencies = listOf(incident) + it.emergencies) }
        showToast("Incident saved locally as unverified report (requires 2 independent witnesses).")
    }

    fun verifyEmergencyIncident(incidentId: String) {
        val uid = activeUid()
        updatePersisted { state ->
            state.copy(emergencies = state.emergencies.map { item ->
                if (item.id == incidentId && item.createdBy != uid && uid !in item.verifiers) {
                    val nextVerifiers = item.verifiers + uid
                    item.copy(
                        verifiers = nextVerifiers,
                        status = if (nextVerifiers.size >= 2) "verified" else item.status
                    )
                } else item
            })
        }
        showToast("Witness verification recorded.")
    }

    fun publishNewsReport(title: String, summary: String, scope: String, sourceName: String, sourceUrl: String, evidenceLevel: String) {
        val user = _uiState.value.persisted.user ?: return
        val report = NewsReport(
            id = "news_${UUID.randomUUID().toString().take(8)}",
            authorId = activeUid(),
            publisher = user.name,
            title = title.trim(),
            summary = summary.trim(),
            scope = scope,
            sourceName = sourceName.trim(),
            sourceUrl = sourceUrl.trim(),
            evidenceLevel = evidenceLevel,
            createdAt = Instant.now().toString()
        )
        updatePersisted { it.copy(news = listOf(report) + it.news) }
        showToast("Source-labelled report published.")
    }

    fun createCompanyPage(name: String, category: String, description: String, city: String, servicesCsv: String, evidenceRef: String) {
        val page = CompanyPage(
            id = "comp_${UUID.randomUUID().toString().take(8)}",
            ownerId = activeUid(),
            name = name.trim(),
            category = category.trim(),
            description = description.trim(),
            city = city.trim(),
            services = servicesCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() },
            evidenceRef = evidenceRef.trim(),
            verificationStatus = "unverified",
            createdAt = Instant.now().toString()
        )
        updatePersisted { it.copy(companies = listOf(page) + it.companies) }
        showToast("Company page created; verification badge remains pending.")
    }

    fun submitCrewApplication(track: String, expertise: String, availability: String, motivation: String) {
        val app = CrewApplication(
            id = "crew_${UUID.randomUUID().toString().take(8)}",
            track = track,
            expertise = expertise.trim(),
            availability = availability,
            motivation = motivation.trim(),
            createdAt = Instant.now().toString()
        )
        updatePersisted { it.copy(crewApplications = listOf(app) + it.crewApplications) }
        showToast("Founding crew application queued.")
    }

    fun recordHumanityLabRun(challengeId: String, score: Int, durationMs: Long, engine: String, rulesVersion: String, boardStateSummary: String) {
        val hash = HashChain.sha256("$challengeId|${activeUid()}|$score|$durationMs|$rulesVersion|$boardStateSummary")
        val sub = HumanityLabSubmission(
            id = "lab_${UUID.randomUUID().toString().take(8)}",
            ownerId = activeUid(),
            challengeId = challengeId,
            score = score,
            durationMs = durationMs,
            engine = engine,
            rulesVersion = rulesVersion,
            solutionHash = hash,
            status = "completed_locally",
            createdAt = Instant.now().toString()
        )
        updatePersisted { state ->
            if (state.labSubmissions.any { it.solutionHash == hash }) state
            else state.copy(labSubmissions = listOf(sub) + state.labSubmissions)
        }
        showToast("Simulation complete — SHA-256 receipt recorded (${HashChain.shortHash(hash, 10)}).")
    }

    fun topWorkspaces(): List<Pair<String, Int>> {
        val names = mapOf(
            "feed" to "Action Feed",
            "missionDesk" to "Mission Desk",
            "videoFeed" to "Video Feed",
            "services" to "Skills & Work",
            "governance" to "Governance",
            "communities" to "Communities",
            "map" to "Nearby Map",
            "messages" to "Messages",
            "humanityLab" to "Humanity Lab",
            "treasury" to "Wallet"
        )
        return _uiState.value.persisted.workspaceVisits
            .filterKeys { names.containsKey(it) }
            .entries
            .sortedByDescending { it.value }
            .take(3)
            .map { (k, v) -> names.getValue(k) to v }
    }

    fun activeAccessAssignments(): List<AccessAssignment> {
        val st = _uiState.value.persisted
        val uid = activeUid()
        val baseline = AccessAssignment("member-self", uid, "member", "personal", uid, "active", "verified account")
        val owned = st.communities.filter { it.ownerId == uid || it.createdBy == uid || it.role == "admin" }
            .map { AccessAssignment("society-admin-${it.id}", uid, "society_admin", "society", it.id, "active", "society creator") }
        return AccessLogic.activeAssignments(listOf(baseline) + owned)
    }

    fun markNotificationsRead() {
        updatePersisted { state ->
            state.copy(notifications = state.notifications.map { it.copy(unread = false) })
        }
    }

    private fun readDeviceTelemetry(): DeviceTelemetry {
        val app = getApplication<Application>()
        val bm = app.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val charging = bm?.isCharging ?: false
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        val online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        return DeviceTelemetry(
            batteryPercent = pct,
            charging = charging,
            networkAvailable = online
        )
    }

    private fun buildBaselineAgents(networkAvailable: Boolean): List<JarvisAgentInfo> = listOf(
        JarvisAgentInfo("personal", "Personal JARVIS", "ready", "Voice, navigation and Keystore AES-GCM device memory"),
        JarvisAgentInfo(
            "world",
            "World Monitor",
            if (networkAvailable) "ready" else "offline",
            if (networkAvailable) "NASA EONET & GDACS public feeds available on demand" else "Offline — cached brief remains readable"
        ),
        JarvisAgentInfo("mesh", "Peer Mesh", "ready", "Signed local queue & SHA-256 chain packets"),
        JarvisAgentInfo("moltbot", "MoltBot", "not-paired", "Pair your PC bridge to inspect local gateway"),
        JarvisAgentInfo("hermes", "Hermes Agent", "not-paired", "Pair your PC bridge to delegate approved research")
    )

    private fun nowLabel(): String =
        DateTimeFormatter.ofPattern("HH:mm").format(java.time.LocalTime.now())

    private fun todayShort(): String =
        DateTimeFormatter.ofPattern("dd MMM").format(LocalDate.now())
}
