package com.example.domain.logic

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round

object GovernanceLogic {
    const val VERSION = "gaigs-governance-1.0"

    data class GovernanceRule(
        val key: String,
        val label: String,
        val discussionHours: Int,
        val votingHours: Int,
        val quorumPercent: Double,
        val approvalPercent: Double,
        val minEvidence: Int
    )

    val rules: Map<String, GovernanceRule> = mapOf(
        "standard" to GovernanceRule("standard", "Standard decision", 72, 72, 40.0, 50.0, 1),
        "constitutional" to GovernanceRule("constitutional", "Constitution amendment", 168, 120, 60.0, 66.67, 2),
        "emergency" to GovernanceRule("emergency", "Verified emergency decision", 1, 6, 20.0, 60.0, 2)
    )

    val choices = listOf("yes", "no", "abstain")

    private val transitions: Map<String, List<String>> = mapOf(
        "draft" to listOf("discussion"),
        "discussion" to listOf("voting", "withdrawn"),
        "voting" to listOf("approved", "rejected", "no_quorum", "canceled"),
        "approved" to listOf("implementation"),
        "implementation" to listOf("completed", "disputed"),
        "disputed" to listOf("implementation", "canceled")
    )

    data class TallyResult(
        val yes: Int,
        val no: Int,
        val abstain: Int,
        val cast: Int,
        val eligible: Int,
        val decisive: Int,
        val turnoutPercent: Double,
        val approvalPercent: Double,
        val quorumMet: Boolean,
        val approved: Boolean,
        val outcome: String,
        val ruleKey: String,
        val rulesVersion: String = VERSION
    )

    data class TransitionCheck(val allowed: Boolean, val reason: String)
    data class VoteValidation(val valid: Boolean, val reason: String)

    fun ruleFor(key: String?): GovernanceRule = rules[key] ?: rules.getValue("standard")

    fun normalizeStatus(value: String?): String =
        (value ?: "draft").trim().lowercase().replace(Regex("\\s+"), "_")

    private fun percent(part: Int, total: Int): Double =
        if (total > 0) round((part.toDouble() / total.toDouble()) * 10000.0) / 100.0 else 0.0

    fun tally(yes: Int, no: Int, abstain: Int, eligibleCount: Int, ruleKey: String = "standard"): TallyResult {
        val y = max(0, yes)
        val n = max(0, no)
        val a = max(0, abstain)
        val eligible = max(0, eligibleCount)
        val cast = y + n + a
        val decisive = y + n
        val turnoutPercent = percent(cast, eligible)
        val approvalPercent = percent(y, decisive)
        val rule = ruleFor(ruleKey)
        val quorumMet = eligible > 0 && turnoutPercent >= rule.quorumPercent
        val approved = quorumMet && decisive > 0 && approvalPercent >= rule.approvalPercent
        val outcome = when {
            !quorumMet -> "no_quorum"
            approved -> "approved"
            else -> "rejected"
        }
        return TallyResult(
            yes = y,
            no = n,
            abstain = a,
            cast = cast,
            eligible = eligible,
            decisive = decisive,
            turnoutPercent = turnoutPercent,
            approvalPercent = approvalPercent,
            quorumMet = quorumMet,
            approved = approved,
            outcome = outcome,
            ruleKey = rule.key
        )
    }

    fun canTransition(
        fromRaw: String?,
        toRaw: String?,
        ruleKey: String = "standard",
        evidenceCount: Int = 0,
        discussionClosed: Boolean = false,
        votingClosed: Boolean = false
    ): TransitionCheck {
        val from = normalizeStatus(fromRaw)
        val to = normalizeStatus(toRaw)
        if (to !in (transitions[from] ?: emptyList())) {
            return TransitionCheck(false, "Invalid lifecycle transition")
        }
        if (from == "discussion" && to == "voting") {
            val rule = ruleFor(ruleKey)
            if (evidenceCount < rule.minEvidence) {
                return TransitionCheck(false, "At least ${rule.minEvidence} evidence record(s) required")
            }
            if (!discussionClosed) {
                return TransitionCheck(false, "Discussion period is still open")
            }
        }
        if (from == "voting" && to in listOf("approved", "rejected", "no_quorum") && !votingClosed) {
            return TransitionCheck(false, "Voting period is still open")
        }
        return TransitionCheck(true, "Allowed by lifecycle rules")
    }

    fun validateVote(
        voterId: String?,
        choice: String?,
        status: String?,
        isEligible: Boolean,
        closesAtMillis: Long? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): VoteValidation {
        if (voterId.isNullOrBlank()) return VoteValidation(false, "A verified voter is required")
        if ((choice ?: "").lowercase() !in choices) return VoteValidation(false, "Invalid ballot choice")
        if (normalizeStatus(status) != "voting") return VoteValidation(false, "This proposal is not open for voting")
        if (!isEligible) return VoteValidation(false, "This account is not eligible in the proposal scope")
        if (closesAtMillis != null && closesAtMillis <= nowMillis) {
            return VoteValidation(false, "Voting has closed")
        }
        return VoteValidation(true, "Ballot is eligible")
    }
}
