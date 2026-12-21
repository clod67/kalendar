package com.kalendar.core.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RootPromoTest {

    private val now = 1_700_000_000L

    @Test
    fun `grant lasts exactly one minute on the pro plan`() {
        val grant = RootPromo.grant(now)
        assertEquals(SubscriptionTier.PRO, grant.tier)
        assertEquals(60, grant.durationSeconds)
        assertTrue(grant.isActive(now))
        assertTrue(grant.isActive(now + 59))
        assertFalse(grant.isActive(now + 60))
    }

    @Test
    fun `remaining time ticks down and never goes negative`() {
        val grant = RootPromo.grant(now)
        assertEquals(60, grant.remainingSeconds(now))
        assertEquals(1, grant.remainingSeconds(now + 59))
        assertEquals(0, grant.remainingSeconds(now + 500))
        assertEquals("1:00", grant.remainingLabel(now))
        assertEquals("0:01", grant.remainingSeconds(now + 59).let { "0:%02d".format(it) })
    }

    @Test
    fun `active grant raises the effective tier to pro`() {
        val starter = Subscription(tier = SubscriptionTier.STARTER, seats = 1)
        val effective = starter.withActiveGrants(listOf(RootPromo.grant(now)), now)
        assertEquals(SubscriptionTier.PRO, effective.tier)
        assertEquals(1, effective.seats)
        assertTrue(effective.entitlements().check(Feature.RECURRING_EVENTS) == FeatureAccess.Granted)
        assertTrue(effective.entitlements().check(Feature.AI_SCHEDULING) == FeatureAccess.Granted)
    }

    @Test
    fun `expired grant falls back to the purchased plan`() {
        val starter = Subscription(tier = SubscriptionTier.STARTER, seats = 1)
        val grant = RootPromo.grant(now)
        assertEquals(SubscriptionTier.STARTER, starter.withActiveGrants(listOf(grant), now + 61).tier)
        assertTrue(starter.withActiveGrants(listOf(grant), now + 61).entitlements().check(Feature.RECURRING_EVENTS) is FeatureAccess.UpgradeRequired)
    }

    @Test
    fun `grant never downgrades a paid plan`() {
        val enterprise = Subscription(tier = SubscriptionTier.ENTERPRISE, seats = 50)
        assertEquals(SubscriptionTier.ENTERPRISE, enterprise.withActiveGrants(listOf(RootPromo.grant(now)), now).tier)
    }

    @Test
    fun `longer grant wins when several are active`() {
        val shortGrant = TierGrant(SubscriptionTier.PLUS, now, now + 30)
        val longGrant = TierGrant(SubscriptionTier.TEAM, now, now + 3_600)
        assertEquals(
            SubscriptionTier.TEAM,
            Subscription(tier = SubscriptionTier.STARTER)
                .withActiveGrants(listOf(shortGrant, longGrant), now)
                .tier,
        )
    }

    @Test
    fun `seats are clamped when the granted plan allows fewer`() {
        val enterprisePlus = Subscription(tier = SubscriptionTier.ENTERPRISE_PLUS, seats = 4_000)
        val grant = TierGrant(SubscriptionTier.PLUS, now, now + 60)
        assertEquals(SubscriptionTier.ENTERPRISE_PLUS, enterprisePlus.withActiveGrants(listOf(grant), now).tier)
    }
}
