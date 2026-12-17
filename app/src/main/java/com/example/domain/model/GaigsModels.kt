package com.example.domain.model

import kotlinx.serialization.Serializable

enum class GaigsScope(val key: String, val label: String) {
    PERSONAL("personal", "Personal"),
    SOCIETY("society", "Society"),
    CITY("city", "City"),
    COUNTRY("country", "Country"),
    GLOBAL("global", "Global");

    companion object {
        fun fromKey(value: String?): GaigsScope =
            entries.firstOrNull { it.key.equals(value?.trim(), ignoreCase = true) } ?: PERSONAL
    }
}

@Serializable
sealed interface GaigsRoute {
    @Serializable data object Overview : GaigsRoute
    @Serializable data object Feed : GaigsRoute
    @Serializable data object Governance : GaigsRoute
    @Serializable data object Projects : GaigsRoute
    @Serializable data object Treasury : GaigsRoute
    @Serializable data object Services : GaigsRoute
    @Serializable data object Communities : GaigsRoute
    @Serializable data object CommunityAdmin : GaigsRoute
    @Serializable data object Constitution : GaigsRoute
    @Serializable data object Messages : GaigsRoute
    @Serializable data object Map : GaigsRoute
    @Serializable data object JarvisHub : GaigsRoute
    @Serializable data object MissionDesk : GaigsRoute
    @Serializable data object Library : GaigsRoute
    @Serializable data object VideoFeed : GaigsRoute
    @Serializable data object Emergency : GaigsRoute
    @Serializable data object News : GaigsRoute
    @Serializable data object Companies : GaigsRoute
    @Serializable data object HumanityLab : GaigsRoute
    @Serializable data object Crew : GaigsRoute
    @Serializable data object Operations : GaigsRoute
    @Serializable data object Dao : GaigsRoute
    @Serializable data object GlobalPulse : GaigsRoute
    @Serializable data object Profile : GaigsRoute
    @Serializable data object Settings : GaigsRoute
}

@Serializable
data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val country: String = "",
    val city: String = "",
    val skills: String = "",
    val bio: String = "",
    val mission: String = "Community governance and transparent action",
    val locationPublic: Boolean = false,
    val lat: Double? = null,
    val lng: Double? = null,
    val kycStatus: String = "not-collected",
    val emailVerified: Boolean = false,
    val accountMode: String = "preview", // "preview" | "sites"
    val communityIds: List<String> = emptyList()
)

@Serializable
data class WalletAccount(
    val id: String = "GAIGS-PREVIEW",
    val currency: String = "GCR",
    val available: Long = 0,
    val reserved: Long = 0,
    val status: String = "preview", // "preview" | "mvp"
    val createdAt: String = ""
)

@Serializable
data class LedgerTransaction(
    val id: String = "",
    val date: String = "",
    val type: String = "",
    val desc: String = "",
    val amount: Long = 0,
    val direction: String = "credit",
    val proof: String = "",
    val status: String = "draft", // "draft" | "recorded"
    val previousHash: String = "",
    val entryHash: String = "",
    val currency: String = "GCR",
    val blockchainTxHash: String? = null,
    val createdAtMillis: Long = 0L
)

@Serializable
data class PostComment(
    val id: String,
    val authorId: String,
    val authorName: String,
    val text: String,
    val createdAt: String
)

@Serializable
data class ActionPost(
    val id: String,
    val authorId: String,
    val name: String,
    val initials: String,
    val scope: String,
    val time: String,
    val type: String, // Problem, Discussion, Evidence, Project update, Learning, Skill needed, Company update, News
    val text: String,
    val media: String = "No media attached",
    val mediaUri: String = "",
    val location: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val locationPrecision: String = "none",
    val reward: Int = 0,
    val evidence: Int = 0,
    val verified: Boolean = false,
    val reaction: String = "", // Support | Useful | Important
    val reactionCount: Int = 0,
    val comments: List<PostComment> = emptyList(),
    val createdAt: String = ""
)

@Serializable
data class Proposal(
    val id: String,
    val title: String,
    val scope: String,
    val scopeId: String = "",
    val ruleKey: String = "standard",
    val rulesVersion: String = "gaigs-governance-1.0",
    val status: String = "voting", // draft, discussion, voting, approved, rejected, no_quorum, canceled, implementation, completed, disputed
    val summary: String,
    val evidenceSummary: String = "",
    val budget: Long = 0,
    val yes: Int = 0,
    val no: Int = 0,
    val abstain: Int = 0,
    val eligibleCount: Int? = null,
    val eligibilityNote: String = "Eligibility is not tracked yet (no community membership in this demo).",
    val deadline: String = "",
    val closesAt: String? = null,
    val discussionClosesAt: String? = null,
    val evidenceCount: Int = 1,
    val risk: String = "Rules engine",
    val projectWalletId: String? = null,
    val projectId: String? = null,
    val milestoneId: String? = null,
    val decisionType: String = "general",
    val createdBy: String = "",
    val createdAt: String = ""
)

@Serializable
data class GovernanceBallotReceipt(
    val id: String,
    val proposalId: String,
    val voterId: String,
    val choice: String,
    val createdAt: String,
    val previousHash: String?,
    val hash: String,
    val rulesVersion: String,
    val mode: String
)

@Serializable
data class ProjectMilestone(
    val id: String,
    val title: String,
    val amount: Long = 0,
    val status: String = "planned", // planned | verification | released | rejected | canceled
    val createdBy: String = "",
    val evidenceHash: String? = null,
    val evidenceSummary: String? = null,
    val evidenceName: String? = null,
    val providerId: String? = null,
    val evidenceSubmittedBy: String? = null,
    val evidenceSubmittedAt: String? = null,
    val verifierId: String? = null,
    val verificationNote: String? = null,
    val verifiedAt: String? = null
)

@Serializable
data class CivicProject(
    val id: String,
    val proposalId: String,
    val name: String,
    val budget: Long = 0,
    val milestones: List<ProjectMilestone> = emptyList(),
    val team: String = "",
    val createdBy: String = "",
    val scope: String = "society",
    val scopeId: String = "",
    val status: String = "draft", // draft | planned | active | funded
    val settlementMode: String = "disabled",
    val eligibleCount: Int? = null,
    val createdAt: String = ""
)

@Serializable
data class ProjectContribution(
    val id: String,
    val projectId: String,
    val memberId: String,
    val amount: Long,
    val currency: String = "PKR",
    val visibility: String = "named",
    val status: String = "awaiting_settlement",
    val createdAt: String = ""
)

@Serializable
data class ServiceSkillProfile(
    val uid: String = "",
    val title: String = "",
    val coverage: String = "Within my city",
    val rate: String = "",
    val description: String = "",
    val city: String = "",
    val country: String = "",
    val updatedAt: String = ""
)

@Serializable
data class ServiceRequest(
    val id: String,
    val createdBy: String,
    val requesterName: String,
    val title: String,
    val description: String,
    val budgetMinor: Long = 0,
    val currency: String = "PKR",
    val scope: String = "city",
    val scopeId: String = "",
    val city: String = "",
    val status: String = "open", // open | offer_selected | canceled
    val selectedOfferId: String? = null,
    val createdAt: String = ""
)

@Serializable
data class ServiceOffer(
    val id: String,
    val requestId: String,
    val providerId: String,
    val providerName: String,
    val amountMinor: Long,
    val currency: String = "PKR",
    val estimatedDays: Int,
    val message: String,
    val status: String = "submitted",
    val createdAt: String = ""
)

@Serializable
data class ServiceOrder(
    val id: String,
    val requestId: String,
    val title: String,
    val requesterId: String,
    val requesterName: String,
    val providerId: String,
    val providerName: String,
    val amountMinor: Long,
    val status: String = "selected", // selected | in_progress | submitted | completed | disputed
    val settlementStatus: String = "not_connected",
    val proofNote: String = "",
    val disputeReason: String = "",
    val createdAt: String = "",
    val updatedAt: String = ""
)

@Serializable
data class Community(
    val id: String,
    val name: String,
    val location: String,
    val purpose: String = "",
    val level: String = "Society",
    val ownerId: String = "",
    val createdBy: String = "",
    val role: String = "",
    val status: String = "registered",
    val members: Int? = null,
    val city: String = "",
    val country: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val createdAt: String = ""
)

@Serializable
data class MembershipRequest(
    val id: String,
    val communityId: String,
    val communityName: String,
    val userId: String,
    val userName: String,
    val residenceStatus: String,
    val area: String,
    val evidenceRef: String,
    val status: String = "pending", // pending | active | rejected | needs_more_evidence
    val role: String = "applicant",
    val reviewReason: String = "",
    val reviewedBy: String = "",
    val reviewedAt: String = "",
    val createdAt: String = ""
)

@Serializable
data class CommunityMember(
    val communityId: String,
    val userId: String,
    val userName: String,
    val role: String = "member", // member | moderator | committee | treasurer | admin
    val status: String = "active",
    val joinedAt: String = ""
)

@Serializable
data class CommunityAuditLog(
    val id: String,
    val communityId: String,
    val action: String,
    val subjectId: String,
    val details: String,
    val actorId: String,
    val actorName: String,
    val createdAt: String
)

@Serializable
data class ContentReport(
    val id: String,
    val postId: String,
    val communityId: String = "",
    val reporterId: String,
    val reason: String,
    val status: String = "open", // open | no_violation | restricted | escalated
    val resolvedBy: String = "",
    val createdAt: String = ""
)

@Serializable
data class FounderClaim(
    val memberId: String,
    val residenceEvidenceRef: String,
    val residenceVerified: Boolean = false,
    val inBoundary: Boolean = false,
    val joinedAt: String = ""
)

@Serializable
data class BoundaryEvidence(
    val id: String,
    val description: String,
    val verified: Boolean = false
)

@Serializable
data class SocietyPetition(
    val id: String,
    val name: String,
    val area: String,
    val center: String,
    val purpose: String,
    val status: String = "verification",
    val createdBy: String = "",
    val founders: List<FounderClaim> = emptyList(),
    val boundaryEvidence: List<BoundaryEvidence> = emptyList(),
    val overlapResolved: Boolean = false,
    val constitutionVersion: String = "GAIGS-CONSTITUTION-1.0.0",
    val createdAt: String = ""
)

@Serializable
data class ClerkMandate(
    val id: String,
    val memberId: String,
    val name: String,
    val scope: String = "Society",
    val termEndsAt: String = "pending",
    val mandate: String = "Publish records and coordinate approved work",
    val status: String = "active",
    val recallSignatures: List<String> = emptyList(),
    val recallReason: String = "",
    val recallEvidence: String = ""
)

@Serializable
data class PrivateMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val recipientId: String,
    val recipientName: String,
    val kind: String = "text",
    val text: String,
    val status: String = "sent", // sent | delivered | read
    val previousHash: String = "",
    val receipt: String = "",
    val createdAt: String = ""
)

@Serializable
data class PublicRoomMessage(
    val id: String,
    val roomType: String, // society | city | country | global
    val roomKey: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val previousHash: String = "",
    val receipt: String = "",
    val createdAt: String = ""
)

@Serializable
data class JarvisMemoryRecord(
    val id: String,
    val kind: String,
    val encryptedPayloadBase64: String,
    val ivBase64: String,
    val tags: List<String> = emptyList(),
    val createdAt: String
)

@Serializable
data class JarvisPreferences(
    val proactiveBrief: Boolean = true,
    val rememberPrompts: Boolean = true,
    val useCommunityContext: Boolean = true,
    val useSkillsContext: Boolean = true,
    val useLedgerContext: Boolean = false,
    val bridgeUrl: String = "https://gaigs-jarvis-v2.qw01.chatgpt.site",
    val language: String = "English",
    val jarvisStyle: String = "Simple and concise"
)

@Serializable
data class JarvisAgentInfo(
    val id: String,
    val name: String,
    val status: String, // ready | online | offline | not-paired
    val detail: String,
    val lastSeen: String? = null
)

@Serializable
data class JarvisChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val auditId: String? = null,
    val timestamp: String
)

@Serializable
data class MissionSourceStatus(
    val name: String,
    val ok: Boolean = false,
    val count: Int = 0,
    val message: String = ""
)

@Serializable
data class MissionSignal(
    val id: String,
    val title: String,
    val summary: String = "",
    val problem: String = "",
    val suggestedAction: String = "",
    val priority: String = "watch",
    val location: String = "",
    val category: String = "",
    val url: String = "",
    val sourceName: String = "Official source",
    val publishedAt: String = ""
)

@Serializable
data class MissionBrief(
    val generatedAt: String? = null,
    val signals: List<MissionSignal> = emptyList(),
    val sourceStatus: List<MissionSourceStatus> = emptyList(),
    val error: String? = null
)

@Serializable
data class EmergencyIncident(
    val id: String,
    val title: String,
    val severity: String,
    val scope: String,
    val scopeId: String,
    val locationLabel: String,
    val description: String,
    val evidenceName: String = "",
    val evidenceUri: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val locationPrecision: String = "none",
    val createdBy: String = "",
    val status: String = "reported", // reported | verified | rejected
    val verifiers: List<String> = emptyList(),
    val createdAt: String = ""
)

@Serializable
data class NewsReport(
    val id: String,
    val authorId: String,
    val publisher: String,
    val title: String,
    val summary: String,
    val scope: String,
    val sourceName: String,
    val sourceUrl: String = "",
    val evidenceLevel: String = "reported", // reported | corroborated | verified
    val createdAt: String = ""
)

@Serializable
data class CompanyPage(
    val id: String,
    val ownerId: String,
    val name: String,
    val category: String,
    val description: String,
    val city: String,
    val services: List<String> = emptyList(),
    val evidenceRef: String = "",
    val verificationStatus: String = "unverified",
    val createdAt: String = ""
)

@Serializable
data class CrewApplication(
    val id: String,
    val track: String,
    val expertise: String,
    val availability: String,
    val motivation: String,
    val status: String = "SUBMITTED",
    val createdAt: String = ""
)

@Serializable
data class HumanityLabSubmission(
    val id: String,
    val ownerId: String,
    val challengeId: String,
    val score: Int,
    val durationMs: Long,
    val engine: String,
    val rulesVersion: String,
    val solutionHash: String,
    val status: String = "completed_locally",
    val createdAt: String = ""
)

@Serializable
data class DaoReceipt(
    val type: String,
    val hash: String,
    val status: String,
    val chain: String,
    val createdAt: String
)

@Serializable
data class DaoState(
    val walletAddress: String = "",
    val chainId: String = "11155111",
    val chainName: String = "Sepolia",
    val governorAddress: String = "",
    val receipts: List<DaoReceipt> = emptyList()
)

@Serializable
data class AccessAssignment(
    val id: String,
    val uid: String,
    val role: String,
    val scope: String,
    val scopeId: String,
    val status: String = "active",
    val source: String = "verified account",
    val expiresAt: String? = null
)

@Serializable
data class AppNotification(
    val id: String,
    val title: String,
    val body: String,
    val time: String,
    val unread: Boolean = true
)

@Serializable
data class CreatorLibraryItem(
    val id: String = "",
    val name: String = "",
    val type: String = "file",
    val size: String? = null,
    val url: String = "",
    val folder: String = "Drive root",
    val folderId: String = ""
)

@Serializable
data class CreatorLibraryFolder(
    val id: String = "",
    val name: String = "",
    val url: String = "",
    val items: List<CreatorLibraryItem> = emptyList()
)

@Serializable
data class CreatorSiteLink(
    val name: String = "",
    val kind: String = "",
    val url: String = "",
    val description: String = ""
)

@Serializable
data class CreatorLibraryIndex(
    val version: String = "",
    val title: String = "MQ Creator & Mission Library",
    val rootUrl: String = "",
    val note: String = "",
    val rootFiles: List<CreatorLibraryItem> = emptyList(),
    val folders: List<CreatorLibraryFolder> = emptyList(),
    val sites: List<CreatorSiteLink> = emptyList()
)

@Serializable
data class GaigsPersistedState(
    val user: UserProfile? = null,
    val sessionToken: String? = null,
    val scope: String = "personal",
    val currentCommunityName: String = "Islamabad pilot community (planned)",
    val wallet: WalletAccount = WalletAccount(),
    val posts: List<ActionPost> = emptyList(),
    val savedPostIds: List<String> = emptyList(),
    val followingAuthorIds: List<String> = emptyList(),
    val hiddenPostIds: List<String> = emptyList(),
    val blockedAuthorIds: List<String> = emptyList(),
    val votes: Map<String, String> = emptyMap(),
    val ballotReceipts: List<GovernanceBallotReceipt> = emptyList(),
    val proposals: List<Proposal> = emptyList(),
    val transactions: List<LedgerTransaction> = emptyList(),
    val projects: List<CivicProject> = emptyList(),
    val projectContributions: List<ProjectContribution> = emptyList(),
    val serviceProfile: ServiceSkillProfile? = null,
    val serviceRequests: List<ServiceRequest> = emptyList(),
    val serviceOffers: List<ServiceOffer> = emptyList(),
    val serviceOrders: List<ServiceOrder> = emptyList(),
    val communities: List<Community> = emptyList(),
    val membershipRequests: List<MembershipRequest> = emptyList(),
    val communityMembers: List<CommunityMember> = emptyList(),
    val communityAudits: List<CommunityAuditLog> = emptyList(),
    val contentReports: List<ContentReport> = emptyList(),
    val societyPetitions: List<SocietyPetition> = emptyList(),
    val clerkMandates: List<ClerkMandate> = emptyList(),
    val privateMessages: List<PrivateMessage> = emptyList(),
    val roomMessages: List<PublicRoomMessage> = emptyList(),
    val jarvisMemories: List<JarvisMemoryRecord> = emptyList(),
    val jarvisPreferences: JarvisPreferences = JarvisPreferences(),
    val workspaceVisits: Map<String, Int> = emptyMap(),
    val emergencies: List<EmergencyIncident> = emptyList(),
    val news: List<NewsReport> = emptyList(),
    val companies: List<CompanyPage> = emptyList(),
    val crewApplications: List<CrewApplication> = emptyList(),
    val labSubmissions: List<HumanityLabSubmission> = emptyList(),
    val dao: DaoState = DaoState(),
    val connections: List<String> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val showSampleData: Boolean = false
)
