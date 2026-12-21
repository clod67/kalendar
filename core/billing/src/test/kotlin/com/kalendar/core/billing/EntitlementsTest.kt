package com.kalendar.core.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionTierCatalogTest {

    @Test
    fun `six plans are exposed with increasing rank and price`() {
        val tiers = SubscriptionTier.entries
        assertEquals(6, tiers.size)
        assertEquals(listOf(0, 1, 2, 3, 4, 5), tiers.map { it.rank })
        assertEquals("Starter", tiers.first().displayName)
        assertEquals("Enterprise+", tiers.last().displayName)

        tiers.zipWithNext { lower, higher ->
            assertTrue("${higher.displayName} must cost more than ${lower.displayName}", higher.monthlyPricePerSeat > lower.monthlyPricePerSeat)
            assertTrue(
                "${higher.displayName} must allow at least as many seats as ${lower.displayName}",
                higher.maxSeats == null || (lower.maxSeats != null && higher.maxSeats >= lower.maxSeats),
            )
        }
    }

    @Test
    fun `features are cumulative from starter to enterprise plus`() {
        SubscriptionTier.entries.zipWithNext { lower, higher ->
            val missing = lower.features - higher.features
            assertTrue("${higher.displayName} is missing $missing", missing.isEmpty())
        }
    }

    @Test
    fun `quotas grow with the plan`() {
        SubscriptionTier.entries.zipWithNext { lower, higher ->
            assertTrue(higher.quotas.maxCalendars > lower.quotas.maxCalendars)
            assertTrue(higher.quotas.maxAttendeesPerEvent > lower.quotas.maxAttendeesPerEvent)
            assertTrue(higher.quotas.auditRetentionDays > lower.quotas.auditRetentionDays)
        }
    }

    @Test
    fun `cheapest tier containing a feature is reported`() {
        assertEquals(SubscriptionTier.STARTER, SubscriptionTier.cheapestIncluding(Feature.SHARED_TEAM_CALENDARS))
        assertEquals(SubscriptionTier.PLUS, SubscriptionTier.cheapestIncluding(Feature.RECURRING_EVENTS))
        assertEquals(SubscriptionTier.PRO, SubscriptionTier.cheapestIncluding(Feature.AI_SCHEDULING))
        assertEquals(SubscriptionTier.TEAM, SubscriptionTier.cheapestIncluding(Feature.PUBLIC_API))
        assertEquals(SubscriptionTier.ENTERPRISE, SubscriptionTier.cheapestIncluding(Feature.SSO_SAML))
        assertEquals(SubscriptionTier.ENTERPRISE_PLUS, SubscriptionTier.cheapestIncluding(Feature.DATA_RESIDENCY))
    }

    @Test
    fun `enterprise is the first plan with attestation lock and sso`() {
        val enterprise = SubscriptionTier.ENTERPRISE
        assertTrue(enterprise.includes(Feature.ATTACHMENT_INTEGRITY_CONTROL))
        assertTrue(enterprise.includes(Feature.SSO_SAML))
        assertFalse(SubscriptionTier.TEAM.includes(Feature.SSO_SAML))
        assertTrue(SubscriptionTier.fromId("enterprise_plus") == SubscriptionTier.ENTERPRISE_PLUS)
        assertEquals(listOf(SubscriptionTier.ENTERPRISE_PLUS), SubscriptionTier.upgradesFrom(SubscriptionTier.ENTERPRISE).map { it })
    }

    @Test
    fun `unlimited seats only on the top plan`() {
        assertEquals(SubscriptionTier.ENTERPRISE_PLUS, SubscriptionTier.entries.single { it.isUnlimitedSeats })
        assertFalse(SubscriptionTier.ENTERPRISE.isUnlimitedSeats)
    }
}

class EntitlementsTest {

    private val teamWorkspace = Subscription(tier = SubscriptionTier.TEAM, seats = 40)

    @Test
    fun `starter cannot schedule recurring events`() {
        val access = Subscription(tier = SubscriptionTier.STARTER, seats = 1).entitlements().check(Feature.RECURRING_EVENTS)
        assertTrue(access is FeatureAccess.UpgradeRequired)
        val upgrade = access as FeatureAccess.UpgradeRequired
        assertEquals(SubscriptionTier.PLUS, upgrade.requiredTier)
        assertEquals(Money(600), upgrade.priceDifferencePerSeat)
    }

    @Test
    fun `team workspace grants api but not sso`() {
        val entitlements = teamWorkspace.entitlements()
        assertEquals(FeatureAccess.Granted, entitlements.check(Feature.PUBLIC_API))
        assertTrue(entitlements.check(Feature.SSO_SAML) is FeatureAccess.UpgradeRequired)
        assertTrue(entitlements.requiresAttestationLock().not())
    }

    @Test
    fun `cancelled subscription blocks everything`() {
        val entitlements = teamWorkspace.copy(status = SubscriptionStatus.CANCELED).entitlements()
        val access = entitlements.check(Feature.SHARED_TEAM_CALENDARS)
        assertTrue(access is FeatureAccess.BlockedByStatus)
    }

    @Test
    fun `seat checks respect the plan ceiling`() {
        val starter = Subscription(tier = SubscriptionTier.STARTER, seats = 3).entitlements()
        assertEquals(SeatAccess.Granted, starter.seatCheck(activeSeats = 2))
        val limited = starter.seatCheck(activeSeats = 3)
        assertTrue(limited is SeatAccess.LimitReached)
        assertEquals(3, (limited as SeatAccess.LimitReached).maxSeats)

        val enterprisePlus = Subscription(tier = SubscriptionTier.ENTERPRISE_PLUS, seats = 900).entitlements()
        assertEquals(SeatAccess.Granted, enterprisePlus.seatCheck(activeSeats = 5_000))
        assertEquals(null, enterprisePlus.remainingSeats(activeSeats = 5_000))
    }

    @Test
    fun `quota helpers count remaining ai credits and calendar limits`() {
        val pro = Subscription(tier = SubscriptionTier.PRO, seats = 10).entitlements()
        assertEquals(100, pro.quotas.aiSchedulingCreditsPerMonth)
        assertEquals(40, pro.aiCreditsLeft(usedThisMonth = 60))
        assertEquals(0, pro.aiCreditsLeft(usedThisMonth = 500))
        assertTrue(pro.withinCalendarLimit(25))
        assertFalse(pro.withinCalendarLimit(26))
        assertTrue(pro.canUseRecurrence())
    }

    @Test
    fun `subscription costs follow plan and cycle`() {
        val annual = Subscription(tier = SubscriptionTier.PRO, seats = 10, cycle = BillingCycle.ANNUAL)
        assertEquals(Money(14_000), annual.monthlyCost())
        assertEquals(Money(140_000), annual.costPerCycle())
        assertEquals(Money(14_000), annual.copy(cycle = BillingCycle.MONTHLY).costPerCycle())
    }

    @Test
    fun `seats are clamped to the plan ceiling`() {
        assertEquals(30, Subscription(tier = SubscriptionTier.PRO, seats = 500).withSeats(500).seats)
        assertEquals(1, Subscription(tier = SubscriptionTier.PRO, seats = 10).withSeats(-4).seats)
    }
}
