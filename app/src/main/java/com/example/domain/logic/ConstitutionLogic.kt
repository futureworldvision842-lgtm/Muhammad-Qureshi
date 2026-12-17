package com.example.domain.logic

import com.example.domain.model.BoundaryEvidence
import com.example.domain.model.FounderClaim
import kotlin.math.max
import kotlin.math.round

object ConstitutionLogic {
    const val VERSION = "GAIGS-CONSTITUTION-1.0.0"

    const val FORMATION_MIN_FOUNDERS = 10
    const val FORMATION_PETITION_DAYS = 14
    const val FORMATION_VOTING_DAYS = 7
    const val FORMATION_QUORUM_PERCENT = 70.0
    const val FORMATION_APPROVAL_PERCENT = 66.67
    const val FORMATION_BOUNDARY_EVIDENCE_MIN = 2

    const val CLERK_NOMINATION_DAYS = 3
    const val CLERK_VOTING_DAYS = 5
    const val CLERK_TERM_DAYS = 365
    const val CLERK_MAX_CONSECUTIVE_TERMS = 2
    const val CLERK_QUORUM_PERCENT = 30.0

    const val RECALL_PETITION_PERCENT = 15.0
    const val RECALL_MIN_DAYS_AFTER_ELECTION = 30
    const val RECALL_VOTING_DAYS = 5
    const val RECALL_QUORUM_PERCENT = 35.0
    const val RECALL_APPROVAL_PERCENT = 50.0

    val CLERK_ACTIONS = listOf(
        "review_membership_evidence",
        "publish_agenda",
        "open_approved_vote",
        "record_meeting_minutes",
        "request_project_evidence",
        "moderate_illegal_content",
        "coordinate_emergency",
        "publish_audit_export"
    )

    val RESERVED_ACTIONS = listOf(
        "cast_member_vote",
        "change_ballot",
        "declare_outcome",
        "release_funds",
        "edit_audit_record",
        "appoint_successor",
        "change_constitution",
        "sell_member_data"
    )

    data class FoundersValidation(
        val valid: Boolean,
        val reasons: List<String>,
        val count: Int,
        val version: String = VERSION
    )

    data class BinaryVoteResult(
        val yes: Int,
        val no: Int,
        val abstain: Int,
        val eligible: Int,
        val cast: Int,
        val turnoutPercent: Double,
        val approvalPercent: Double,
        val quorumMet: Boolean,
        val approvalMet: Boolean,
        val passed: Boolean
    )

    data class FormationEvaluation(
        val passed: Boolean,
        val founders: FoundersValidation,
        val boundaryValid: Boolean,
        val noOverlap: Boolean,
        val vote: BinaryVoteResult,
        val reasons: List<String>,
        val version: String = VERSION
    )

    private fun round2(v: Double): Double = round(v * 100.0) / 100.0

    fun validateFounders(founders: List<FounderClaim>): FoundersValidation {
        val reasons = mutableListOf<String>()
        if (founders.size < FORMATION_MIN_FOUNDERS) {
            reasons.add("At least $FORMATION_MIN_FOUNDERS verified founding residents are required.")
        }
        val ids = founders.map { it.memberId.trim() }.filter { it.isNotEmpty() }
        if (ids.size != ids.toSet().size) {
            reasons.add("Each founding resident may appear only once.")
        }
        if (founders.any { it.memberId.isBlank() || !it.residenceVerified || !it.inBoundary }) {
            reasons.add("Every founder needs a verified residence claim inside the proposed boundary.")
        }
        return FoundersValidation(reasons.isEmpty(), reasons, founders.size)
    }

    fun evaluateBinaryVote(
        yes: Int = 0,
        no: Int = 0,
        abstain: Int = 0,
        eligible: Int = 0,
        quorumPercent: Double,
        approvalPercent: Double
    ): BinaryVoteResult {
        val y = max(0, yes)
        val n = max(0, no)
        val a = max(0, abstain)
        val e = max(0, eligible)
        val cast = y + n + a
        val decisive = y + n
        val turnout = if (e > 0) cast.toDouble() / e * 100.0 else 0.0
        val approval = if (decisive > 0) y.toDouble() / decisive * 100.0 else 0.0
        val quorumMet = e > 0 && turnout + 1e-9 >= quorumPercent
        val approvalMet = decisive > 0 && approval + 1e-9 >= approvalPercent
        return BinaryVoteResult(
            yes = y,
            no = n,
            abstain = a,
            eligible = e,
            cast = cast,
            turnoutPercent = round2(turnout),
            approvalPercent = round2(approval),
            quorumMet = quorumMet,
            approvalMet = approvalMet,
            passed = quorumMet && approvalMet
        )
    }

    fun evaluateFormation(
        founders: List<FounderClaim>,
        boundaryEvidence: List<BoundaryEvidence>,
        overlapResolved: Boolean,
        yes: Int = 0,
        no: Int = 0,
        abstain: Int = 0,
        eligible: Int = 0
    ): FormationEvaluation {
        val foundersCheck = validateFounders(founders)
        val boundaryValid = boundaryEvidence.count { it.verified } >= FORMATION_BOUNDARY_EVIDENCE_MIN
        val vote = evaluateBinaryVote(
            yes = yes,
            no = no,
            abstain = abstain,
            eligible = eligible,
            quorumPercent = FORMATION_QUORUM_PERCENT,
            approvalPercent = FORMATION_APPROVAL_PERCENT
        )
        val passed = foundersCheck.valid && boundaryValid && overlapResolved && vote.passed
        val reasons = buildList {
            addAll(foundersCheck.reasons)
            if (!boundaryValid) add("Independent boundary evidence is incomplete.")
            if (!overlapResolved) add("Boundary overlap or appeal is unresolved.")
            if (!vote.quorumMet) add("Formation quorum was not met.")
            if (vote.quorumMet && !vote.approvalMet) add("Formation approval threshold was not met.")
        }
        return FormationEvaluation(passed, foundersCheck, boundaryValid, overlapResolved, vote, reasons)
    }
}
