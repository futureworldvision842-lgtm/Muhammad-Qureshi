package com.example

import com.example.domain.crypto.HashChain
import com.example.domain.logic.AccessLogic
import com.example.domain.logic.ConstitutionLogic
import com.example.domain.logic.GovernanceLogic
import com.example.domain.logic.MarketplaceLogic
import com.example.domain.logic.ProjectLogic
import com.example.domain.logic.SocialLogic
import com.example.domain.model.ActionPost
import com.example.domain.model.FounderClaim
import com.example.domain.model.ProjectMilestone
import com.example.domain.model.ServiceRequest
import com.example.domain.model.UserProfile
import org.junit.Assert.*
import org.junit.Test

class DomainLogicTest {

    @Test
    fun governanceTallyRequiresQuorumAndApproval() {
        val noQuorum = GovernanceLogic.tally(yes = 30, no = 0, abstain = 0, eligibleCount = 100, ruleKey = "standard")
        assertFalse(noQuorum.quorumMet)
        assertEquals("no_quorum", noQuorum.outcome)

        val approved = GovernanceLogic.tally(yes = 35, no = 10, abstain = 0, eligibleCount = 100, ruleKey = "standard")
        assertTrue(approved.quorumMet)
        assertTrue(approved.approved)
        assertEquals("approved", approved.outcome)
    }

    @Test
    fun constitutionRejectsLessThanTenFounders() {
        val founders = (1..9).map {
            FounderClaim("m$it", "ref-$it", residenceVerified = true, inBoundary = true)
        }
        val check = ConstitutionLogic.validateFounders(founders)
        assertFalse(check.valid)
    }

    @Test
    fun projectReleaseBlocksSelfVerification() {
        val milestone = ProjectMilestone(
            id = "m1",
            title = "Water tank",
            amount = 5000,
            status = "verification",
            createdBy = "user1",
            evidenceHash = "sha256:abc",
            providerId = "provider1",
            verifierId = "provider1"
        )
        val res = ProjectLogic.releaseEligibility(
            projectStatus = "active",
            milestone = milestone,
            approval = ProjectLogic.ReleaseApproval("p1", "m1", true)
        )
        assertFalse(res.eligible)
        assertTrue(res.reasons.any { it.contains("Provider cannot verify") })
    }

    @Test
    fun accessLogicAlwaysForbidsForbiddenActions() {
        assertFalse(AccessLogic.can("system_admin", "change_ballot"))
        assertFalse(AccessLogic.can("society_admin", "move_user_money"))
        assertTrue(AccessLogic.can("member", "vote_self"))
    }

    @Test
    fun socialRankingOrdersMatchedRecentPostsHigher() {
        val user = UserProfile(uid = "u1", name = "Amina", city = "Islamabad", skills = "solar, water")
        val matchPost = ActionPost(
            id = "p1", authorId = "a1", name = "Bilal", initials = "B",
            scope = "city", time = "Just now", type = "Problem",
            text = "Solar water filtration inspection complete",
            location = "Islamabad", mediaUri = "content://img/1", verified = true
        )
        val unrelatedPost = ActionPost(
            id = "p2", authorId = "a2", name = "Zara", initials = "Z",
            scope = "global", time = "Just now", type = "Discussion",
            text = "General thoughts", location = "London"
        )
        val ranked = SocialLogic.rankPosts(listOf(unrelatedPost, matchPost), user, "city", "for-you")
        assertEquals("p1", ranked.first().post.id)
    }

    @Test
    fun marketplaceRankingPrioritizesSkillAndCityMatch() {
        val r1 = ServiceRequest("s1", "u1", "A", "Solar panel wiring", "Install 3kW solar array", 50000, city = "Islamabad")
        val r2 = ServiceRequest("s2", "u2", "B", "Bookkeeping", "Tax review", 20000, city = "Karachi")
        val ranked = MarketplaceLogic.rankRequests(listOf(r2, r1), userSkills = "solar, electrical", userCity = "Islamabad")
        assertEquals("s1", ranked.first().request.id)
    }

    @Test
    fun sha256ProducesDeterministic64Hex() {
        val h1 = HashChain.sha256("gaigs-test")
        val h2 = HashChain.sha256("gaigs-test")
        assertEquals(64, h1.length)
        assertEquals(h1, h2)
    }
}
