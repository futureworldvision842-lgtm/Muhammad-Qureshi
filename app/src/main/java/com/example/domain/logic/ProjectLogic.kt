package com.example.domain.logic

import com.example.domain.model.ProjectContribution
import com.example.domain.model.ProjectMilestone
import java.time.Instant
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

object ProjectLogic {
    const val VERSION = "GAIGS-PROJECTS-1.0.0"
    private val terminal = setOf("released", "rejected", "canceled")

    data class ReleaseApproval(val proposalId: String?, val milestoneId: String?, val passed: Boolean)
    data class EligibilityResult(val eligible: Boolean, val reasons: List<String>, val version: String = VERSION)
    data class FundingSummary(val confirmed: Long, val target: Long, val remaining: Long, val percent: Double)

    fun releaseEligibility(
        projectStatus: String?,
        milestone: ProjectMilestone?,
        approval: ReleaseApproval?
    ): EligibilityResult {
        val reasons = mutableListOf<String>()
        if ((projectStatus ?: "").lowercase() !in setOf("active", "funded")) {
            reasons.add("Project must be active or funded.")
        }
        if (milestone == null || milestone.status.lowercase() in terminal) {
            reasons.add("Milestone is not open for verification.")
        }
        if (milestone?.evidenceHash.isNullOrBlank()) {
            reasons.add("Evidence hash is required.")
        }
        if (milestone?.providerId.isNullOrBlank()) {
            reasons.add("Selected provider is required.")
        }
        if (milestone?.verifierId.isNullOrBlank()) {
            reasons.add("An independent verifier is required.")
        }
        if (!milestone?.providerId.isNullOrBlank() && milestone?.verifierId == milestone?.providerId) {
            reasons.add("Provider cannot verify their own milestone.")
        }
        if (!milestone?.createdBy.isNullOrBlank() && milestone?.verifierId == milestone?.createdBy) {
            reasons.add("Milestone creator cannot be the only verifier.")
        }
        if (approval?.proposalId.isNullOrBlank() || approval?.passed != true) {
            reasons.add("A passed release decision is required.")
        }
        if (approval?.milestoneId != milestone?.id) {
            reasons.add("Release decision does not match this milestone.")
        }
        if ((milestone?.amount ?: 0L) <= 0L) {
            reasons.add("Milestone amount must be positive.")
        }
        return EligibilityResult(reasons.isEmpty(), reasons)
    }

    fun contributionDraft(
        amount: Long,
        projectId: String,
        memberId: String,
        visibility: String = "named",
        currency: String = "PKR"
    ): ProjectContribution {
        require(projectId.isNotBlank() && memberId.isNotBlank() && amount > 0L) {
            "Project, member and a positive amount are required."
        }
        return ProjectContribution(
            id = "contribution_${java.lang.Long.toString(System.currentTimeMillis(), 36)}",
            projectId = projectId,
            memberId = memberId,
            amount = amount,
            currency = currency,
            visibility = visibility,
            status = "awaiting_settlement",
            createdAt = Instant.now().toString()
        )
    }

    fun fundingSummary(contributions: List<ProjectContribution>, budget: Long): FundingSummary {
        val confirmed = contributions.filter { it.status == "confirmed" }.sumOf { it.amount }
        val target = max(0L, budget)
        val remaining = max(0L, target - confirmed)
        val percent = if (target > 0L) {
            min(100.0, round((confirmed.toDouble() / target.toDouble()) * 10000.0) / 100.0)
        } else 0.0
        return FundingSummary(confirmed, target, remaining, percent)
    }
}
