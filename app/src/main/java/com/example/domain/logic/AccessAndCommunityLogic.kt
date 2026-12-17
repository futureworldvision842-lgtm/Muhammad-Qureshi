package com.example.domain.logic

import com.example.domain.model.AccessAssignment
import com.example.domain.model.MembershipRequest
import java.time.Instant
import kotlin.math.*

object AccessLogic {
    val rolePermissions: Map<String, List<String>> = mapOf(
        "member" to listOf("view_public", "create_post", "create_proposal", "vote_self", "apply_service", "submit_evidence"),
        "society_moderator" to listOf("view_public", "moderate_content", "view_audit"),
        "society_committee" to listOf("view_public", "manage_members", "verify_milestone", "view_audit"),
        "society_treasurer" to listOf("view_public", "record_treasury", "view_audit"),
        "society_admin" to listOf("view_public", "manage_members", "moderate_content", "manage_society_workspace", "view_audit"),
        "city_operator" to listOf("view_public", "manage_scope_directory", "coordinate_mission", "moderate_escalation", "view_audit"),
        "country_operator" to listOf("view_public", "manage_scope_directory", "coordinate_mission", "moderate_escalation", "view_audit"),
        "global_operator" to listOf("view_public", "manage_scope_directory", "coordinate_mission", "moderate_escalation", "view_audit"),
        "auditor" to listOf("view_public", "view_audit", "export_audit"),
        "system_admin" to listOf("view_public", "configure_platform", "manage_operator_assignments", "security_response", "view_audit")
    )

    val forbidden = setOf(
        "vote_for_other",
        "erase_audit",
        "change_ballot",
        "move_user_money",
        "unilateral_public_fund_release"
    )

    fun validRole(role: String): Boolean = rolePermissions.containsKey(role)

    fun can(role: String, action: String): Boolean {
        if (action in forbidden) return false
        return rolePermissions[role]?.contains(action) == true
    }

    fun activeAssignments(assignments: List<AccessAssignment>, nowMillis: Long = System.currentTimeMillis()): List<AccessAssignment> =
        assignments.filter { a ->
            a.status == "active" && validRole(a.role) && (a.expiresAt == null ||
                (runCatching { Instant.parse(a.expiresAt).toEpochMilli() }.getOrElse { Long.MAX_VALUE }) > nowMillis)
        }

    fun roleLabel(role: String): String =
        role.split('_').joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
}

object CommunityLogic {
    val roles = listOf("member", "moderator", "committee", "treasurer", "admin")
    val decisions = listOf("approved", "rejected", "needs_more_evidence")

    fun canManage(role: String?): Boolean = role == "admin" || role == "committee"

    fun validRole(role: String): Boolean = role in roles

    fun reviewRequest(
        request: MembershipRequest,
        decision: String,
        reason: String,
        actorId: String
    ): MembershipRequest {
        require(decision in decisions) { "Invalid membership decision" }
        val trimmed = reason.trim()
        if (decision != "approved") {
            require(trimmed.isNotEmpty()) { "A reason is required" }
        }
        return request.copy(
            status = if (decision == "approved") "active" else decision,
            role = if (decision == "approved") "member" else request.role.ifBlank { "applicant" },
            reviewReason = trimmed,
            reviewedBy = actorId,
            reviewedAt = Instant.now().toString()
        )
    }

    fun distanceKm(lat1: Double?, lng1: Double?, lat2: Double?, lng2: Double?): Double? {
        if (lat1 == null || lng1 == null || lat2 == null || lng2 == null) return null
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val q = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2.0)
        return 6371.0 * 2.0 * atan2(sqrt(q), sqrt(1.0 - q))
    }
}
