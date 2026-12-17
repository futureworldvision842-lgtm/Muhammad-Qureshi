package com.example.domain.logic

import com.example.domain.model.ActionPost
import com.example.domain.model.UserProfile
import java.time.Instant
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object SocialLogic {
    val reactionOrder = listOf("Support", "Useful", "Important")

    val RANK_WEIGHTS: Map<String, Int> = linkedMapOf(
        "relevance" to 30,
        "proximity" to 25,
        "evidence" to 20,
        "trust" to 15,
        "freshness" to 10
    )

    val feedModes = listOf(
        "for-you" to "For you",
        "nearby" to "Nearby",
        "latest" to "Latest",
        "impact" to "Verified impact"
    )

    val feedFilters = listOf(
        "All",
        "Nearby",
        "Following",
        "My society",
        "City",
        "Country",
        "Global",
        "Saved"
    )

    data class ScoredPost(
        val post: ActionPost,
        val score: Int,
        val reasons: List<String>
    )

    fun nextReaction(current: String): String {
        val idx = reactionOrder.indexOf(current)
        return reactionOrder[(idx + 1) % reactionOrder.size]
    }

    fun filterPosts(
        posts: List<ActionPost>,
        filter: String,
        city: String,
        following: List<String>,
        saved: List<String>
    ): List<ActionPost> = when (filter) {
        "Following" -> posts.filter { it.authorId in following }
        "Saved" -> posts.filter { it.id in saved }
        "My society" -> posts.filter { it.scope.equals("society", ignoreCase = true) }
        "City" -> posts.filter {
            it.scope.equals("city", ignoreCase = true) ||
                (city.isNotBlank() && it.location.contains(city, ignoreCase = true))
        }
        "Country" -> posts.filter { it.scope.equals("country", ignoreCase = true) }
        "Global" -> posts.filter { it.scope.equals("global", ignoreCase = true) }
        "Nearby" -> posts.filter {
            (city.isNotBlank() && it.location.contains(city, ignoreCase = true)) ||
                it.scope.lowercase() in setOf("society", "city")
        }
        else -> posts
    }

    private fun tokens(value: String): Set<String> =
        value.lowercase()
            .split(Regex("[^a-z0-9+#]+"))
            .filter { it.length > 2 }
            .take(80)
            .toSet()

    private fun overlap(left: Set<String>, right: Set<String>): Double {
        if (left.isEmpty() || right.isEmpty()) return 0.0
        val matches = left.count { it in right }
        return min(1.0, matches.toDouble() / max(2, min(left.size, 8)).toDouble())
    }

    private fun ageScore(post: ActionPost, nowMillis: Long): Double {
        val parsed = runCatching { Instant.parse(post.createdAt).toEpochMilli() }.getOrNull() ?: return 0.45
        val hours = max(0.0, (nowMillis - parsed) / 3_600_000.0)
        return max(0.0, 1.0 - hours / (24.0 * 14.0))
    }

    fun scorePost(
        post: ActionPost,
        user: UserProfile?,
        activeScope: String,
        mode: String,
        nowMillis: Long = System.currentTimeMillis()
    ): ScoredPost {
        val profileTokens = tokens("${user?.skills.orEmpty()} ${user?.mission.orEmpty()}")
        val contentTokens = tokens("${post.type} ${post.text}")
        val relevance = overlap(profileTokens, contentTokens)
        val city = user?.city.orEmpty().lowercase()
        val location = post.location.lowercase()
        val sameCity = city.isNotBlank() && location.contains(city)
        val scopeMatch = post.scope.equals(activeScope, ignoreCase = true)
        val proximity = when {
            sameCity -> 1.0
            scopeMatch -> 0.72
            post.scope.equals("global", ignoreCase = true) -> 0.25
            else -> 0.40
        }
        val evidence = min(
            1.0,
            (if (post.mediaUri.isNotBlank()) 0.5 else 0.0) +
                (if (post.location.isNotBlank()) 0.25 else 0.0) +
                (if (post.evidence > 0) 0.25 else 0.0)
        )
        val trust = min(
            1.0,
            (if (post.verified) 0.55 else 0.0) +
                (if (post.reward > 0) 0.25 else 0.0) +
                (if (post.authorId.isNotBlank()) 0.2 else 0.0)
        )
        val freshness = ageScore(post, nowMillis)
        val total = when (mode) {
            "nearby" -> proximity * 60 + freshness * 20 + evidence * 20
            "latest" -> freshness * 85 + evidence * 15
            "impact" -> evidence * 45 + trust * 35 + relevance * 20
            else -> relevance * RANK_WEIGHTS.getValue("relevance") +
                proximity * RANK_WEIGHTS.getValue("proximity") +
                evidence * RANK_WEIGHTS.getValue("evidence") +
                trust * RANK_WEIGHTS.getValue("trust") +
                freshness * RANK_WEIGHTS.getValue("freshness")
        }
        val reasons = buildList {
            if (sameCity) add("near ${user?.city}")
            else if (scopeMatch) add("$activeScope scope")
            if (relevance >= 0.2) add("matches declared interests")
            if (evidence >= 0.5) add("has public evidence")
            if (freshness >= 0.75) add("recent")
        }.take(3)
        return ScoredPost(post, total.roundToInt(), reasons)
    }

    fun rankPosts(
        posts: List<ActionPost>,
        user: UserProfile?,
        activeScope: String,
        mode: String,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ScoredPost> {
        val queue = posts.map { scorePost(it, user, activeScope, mode, nowMillis) }
            .sortedByDescending { it.score }
            .toMutableList()
        val result = mutableListOf<ScoredPost>()
        while (queue.isNotEmpty()) {
            val recentAuthors = result.takeLast(2).map { it.post.authorId.ifBlank { it.post.name } }
            var idx = queue.indexOfFirst { (it.post.authorId.ifBlank { it.post.name }) !in recentAuthors }
            if (idx < 0) idx = 0
            result.add(queue.removeAt(idx))
        }
        return result
    }
}
