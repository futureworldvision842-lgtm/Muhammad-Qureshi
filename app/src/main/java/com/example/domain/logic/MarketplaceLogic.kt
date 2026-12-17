package com.example.domain.logic

import com.example.domain.model.ServiceOffer
import com.example.domain.model.ServiceRequest
import java.time.Instant
import kotlin.math.floor
import kotlin.math.max

object MarketplaceLogic {
    private val requestTransitions: Map<String, List<String>> = mapOf(
        "open" to listOf("offer_selected", "canceled"),
        "offer_selected" to listOf("in_progress", "canceled"),
        "selected" to listOf("in_progress", "disputed"),
        "in_progress" to listOf("submitted", "disputed"),
        "submitted" to listOf("completed", "disputed"),
        "disputed" to listOf("in_progress", "canceled", "resolved"),
        "completed" to emptyList(),
        "canceled" to emptyList(),
        "resolved" to emptyList()
    )

    data class RankedServiceRequest(val request: ServiceRequest, val matchScore: Int)

    fun canTransition(from: String?, to: String?): Boolean =
        (requestTransitions[from.orEmpty()] ?: emptyList()).contains(to.orEmpty())

    fun validateRequest(request: ServiceRequest): ServiceRequest {
        val title = request.title.trim()
        val description = request.description.trim()
        require(title.length >= 3 && description.length >= 10) { "Title and description are required" }
        require(request.budgetMinor >= 0L) { "Budget must be a non-negative integer" }
        return request.copy(title = title.take(160), description = description.take(3000))
    }

    fun validateOffer(offer: ServiceOffer): ServiceOffer {
        val message = offer.message.trim()
        require(offer.amountMinor > 0L) { "Offer amount must be positive" }
        require(offer.estimatedDays in 1..365) { "Delivery time must be 1-365 days" }
        require(message.length >= 5) { "Explain the offer" }
        return offer.copy(message = message.take(1200))
    }

    fun rankRequests(
        requests: List<ServiceRequest>,
        userSkills: String,
        userCity: String,
        nowMillis: Long = System.currentTimeMillis()
    ): List<RankedServiceRequest> {
        val skills = userSkills.lowercase().split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val city = userCity.trim().lowercase()
        return requests.map { req ->
            val text = "${req.title} ${req.description}".lowercase()
            val skillScore = skills.count { text.contains(it) } * 30
            val cityScore = if (city.isNotEmpty() && req.city.trim().lowercase() == city) 25 else 0
            val createdMs = runCatching { Instant.parse(req.createdAt).toEpochMilli() }.getOrElse { nowMillis }
            val ageDays = floor(((nowMillis - createdMs).coerceAtLeast(0L)) / 86_400_000.0).toInt()
            val freshness = max(0, 20 - ageDays)
            RankedServiceRequest(req, skillScore + cityScore + freshness)
        }.sortedWith(
            compareByDescending<RankedServiceRequest> { it.matchScore }
                .thenByDescending { it.request.createdAt }
        )
    }
}
