package com.kalendar.core.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanCatalogTest {

    @Test
    fun `annual billing grants two free months`() {
        val quote = PlanCatalog.quote(SubscriptionTier.PRO, BillingCycle.ANNUAL, seats = 10)
        assertEquals(Money(140_000), quote.totalPerCycle)
        assertEquals(Money(140_000), quote.totalPerYear)
        assertEquals(Money(28_000), quote.annualSavings)
        assertEquals(Money(11_66), quote.effectivePerSeatPerMonth)
        assertEquals(16, PlanCatalog.annualDiscountPercent())
    }

    @Test
    fun `monthly billing has no savings`() {
        val quote = PlanCatalog.quote(SubscriptionTier.PLUS, BillingCycle.MONTHLY, seats = 4)
        assertEquals(Money(2_400), quote.totalPerCycle)
        assertEquals(Money(28_800), quote.totalPerYear)
        assertTrue(quote.annualSavings.isZero)
    }

    @Test
    fun `seats are clamped to the plan ceiling when quoting`() {
        val quote = PlanCatalog.quote(SubscriptionTier.STARTER, BillingCycle.MONTHLY, seats = 99)
        assertEquals(3, quote.seats)
        assertTrue(quote.totalPerCycle.isZero)
    }

    @Test
    fun `proration charges only the remaining days of the cycle`() {
        val current = Subscription(tier = SubscriptionTier.PRO, seats = 10, cycle = BillingCycle.ANNUAL)
        val quote = PlanCatalog.proration(
            current = current,
            targetTier = SubscriptionTier.ENTERPRISE,
            daysRemaining = 100,
            daysInCycle = 365,
        )
        assertEquals(Money(140_000).scaled(100, 365), quote.creditForUnusedTime)
        assertEquals(Money(390_000).scaled(100, 365), quote.chargeForNewPlan)
        assertTrue(quote.dueNow.minorUnits > 0)
        assertFalse(quote.isCredit)
    }

    @Test
    fun `downgrade produces a credit instead of a charge`() {
        val current = Subscription(tier = SubscriptionTier.ENTERPRISE, seats = 20, cycle = BillingCycle.ANNUAL)
        val quote = PlanCatalog.proration(
            current = current,
            targetTier = SubscriptionTier.PLUS,
            daysRemaining = 180,
            daysInCycle = 365,
        )
        assertTrue(quote.isCredit)
        assertEquals((quote.creditForUnusedTime - quote.chargeForNewPlan).absolute, quote.dueNow)
    }

    @Test
    fun `recommended tier follows team size and compliance needs`() {
        assertEquals(SubscriptionTier.STARTER, PlanCatalog.recommendedTier(activeSeats = 2, needsSso = false, needsApi = false))
        assertEquals(SubscriptionTier.PLUS, PlanCatalog.recommendedTier(activeSeats = 6, needsSso = false, needsApi = false))
        assertEquals(SubscriptionTier.PRO, PlanCatalog.recommendedTier(activeSeats = 24, needsSso = false, needsApi = false))
        assertEquals(SubscriptionTier.TEAM, PlanCatalog.recommendedTier(activeSeats = 24, needsSso = false, needsApi = true))
        assertEquals(SubscriptionTier.ENTERPRISE, PlanCatalog.recommendedTier(activeSeats = 24, needsSso = true, needsApi = false))
        assertEquals(
            SubscriptionTier.ENTERPRISE_PLUS,
            PlanCatalog.recommendedTier(activeSeats = 5_000, needsSso = true, needsApi = true),
        )
    }

    @Test
    fun `feature matrix lists every feature with its entry plan`() {
        val matrix = PlanCatalog.featureMatrix()
        assertEquals(Feature.entries.size, matrix.size)
        assertTrue(matrix.all { it.includedIn.isNotEmpty() })
        assertEquals(1, matrix.single { it.feature == Feature.DATA_RESIDENCY }.includedIn.size)
    }

    @Test
    fun `money formats and compares`() {
        assertEquals("$14.00", Money(1400).formatted())
        assertEquals("-$5.50", Money(-550).formatted())
        assertTrue(Money(100) < Money(200))
        assertEquals(Money(300), Money(100) + Money(200))
    }
}

class WorkspaceTest {

    private fun workspace(
        tier: SubscriptionTier = SubscriptionTier.TEAM,
        seats: Int = 5,
        memberCount: Int = 3,
    ): Workspace = Workspace(
        id = "ws-1",
        name = "Northwind",
        domain = "northwind.example",
        subscription = Subscription(tier = tier, seats = seats),
        members = (1..memberCount).map {
            Member(id = "m$it", displayName = "Member $it", email = "m$it@northwind.example")
        },
    )

    @Test
    fun `seat summary reports utilisation`() {
        val seats = workspace(seats = 10, memberCount = 4).seats
        assertEquals(4, seats.used)
        assertEquals(10, seats.purchased)
        assertEquals(0.4f, seats.utilisation, 0.001f)
        assertEquals(90, seats.seatsAvailableToBuy)
        assertFalse(seats.isOverLimit)
    }

    @Test
    fun `invites are blocked when the plan ceiling is reached`() {
        val starter = workspace(tier = SubscriptionTier.STARTER, seats = 3, memberCount = 3)
        val result = starter.invite(Member(id = "m9", displayName = "New", email = "new@northwind.example"))
        assertTrue(result is InviteResult.SeatLimit)
        assertEquals(3, (result as InviteResult.SeatLimit).access.maxSeats)
    }

    @Test
    fun `invites succeed and reject duplicates`() {
        val team = workspace(memberCount = 2)
        val invited = team.invite(Member(id = "m9", displayName = "New", email = "new@northwind.example"))
        assertTrue(invited is InviteResult.Success)
        val updated = (invited as InviteResult.Success).workspace
        assertEquals(1, updated.pendingInvites.size)
        assertEquals(2, updated.activeMembers.size)

        val duplicate = updated.invite(Member(id = "m10", displayName = "Dup", email = "M1@northwind.example"))
        assertTrue(duplicate is InviteResult.DuplicateEmail)
    }

    @Test
    fun `upgrading a workspace unlocks enterprise features`() {
        val upgraded = workspace(tier = SubscriptionTier.TEAM).upgrade(SubscriptionTier.ENTERPRISE, seats = 25)
        assertEquals(SubscriptionTier.ENTERPRISE, upgraded.subscription.tier)
        assertEquals(FeatureAccess.Granted, upgraded.entitlements.check(Feature.SSO_SAML))
    }

    @Test
    fun `coverage metrics describe security posture`() {
        val ws = workspace().let { base ->
            base.copy(
                members = base.members.mapIndexed { index, member ->
                    member.copy(hasMfa = index < 2, devicesAttested = index == 0)
                },
            )
        }
        assertEquals(2f / 3f, ws.mfaCoverage, 0.001f)
        assertEquals(1f / 3f, ws.attestedDeviceCoverage, 0.001f)
    }

    @Test
    fun `roles can manage lower roles only`() {
        assertTrue(MemberRole.ADMIN.canManage(MemberRole.MEMBER))
        assertTrue(MemberRole.OWNER.canManage(MemberRole.OWNER))
        assertFalse(MemberRole.MEMBER.canManage(MemberRole.MANAGER))
    }
}
