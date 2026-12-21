package com.kalendar.core.billing

import kotlinx.serialization.Serializable

enum class SubscriptionStatus {
    TRIALING,
    ACTIVE,
    PAST_DUE,
    CANCELED,
}

sealed interface FeatureAccess {
    data object Granted : FeatureAccess

    data class UpgradeRequired(
        val feature: Feature,
        val currentTier: SubscriptionTier,
        val requiredTier: SubscriptionTier,
        val priceDifferencePerSeat: Money,
    ) : FeatureAccess

    data class BlockedByStatus(val status: SubscriptionStatus) : FeatureAccess
}

sealed interface SeatAccess {
    data object Granted : SeatAccess

    data class LimitReached(
        val tier: SubscriptionTier,
        val maxSeats: Int,
        val requestedSeats: Int,
    ) : SeatAccess
}

data class Subscription(
    val tier: SubscriptionTier = SubscriptionTier.STARTER,
    val seats: Int = 1,
    val cycle: BillingCycle = BillingCycle.ANNUAL,
    val status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
    val renewalDay: Int = 1,
) {
    val isTrialing: Boolean get() = status == SubscriptionStatus.TRIALING

    val isPayable: Boolean get() = tier != SubscriptionTier.STARTER

    fun monthlyCost(): Money = tier.monthlyPricePerSeat * seats

    fun costPerCycle(): Money =
        if (cycle == BillingCycle.ANNUAL) {
            tier.monthlyPricePerSeat * seats * cycle.billedMonths
        } else {
            monthlyCost()
        }

    fun entitlements(): Entitlements = Entitlements(subscription = this)

    fun upgradeTo(tier: SubscriptionTier, seats: Int = this.seats): Subscription =
        copy(tier = tier, seats = seats.coerceAtMost(tier.maxSeats ?: Int.MAX_VALUE))

    fun withSeats(seats: Int): Subscription {
        val maxSeats = tier.maxSeats ?: Int.MAX_VALUE
        return copy(seats = seats.coerceIn(1, maxSeats))
    }
}

data class Entitlements(val subscription: Subscription) {

    val tier: SubscriptionTier get() = subscription.tier

    val quotas: Quotas get() = subscription.tier.quotas

    val seats: Int get() = subscription.seats

    fun includes(feature: Feature): Boolean =
        subscription.tier.includes(feature) && subscription.status != SubscriptionStatus.CANCELED

    fun check(feature: Feature): FeatureAccess {
        if (subscription.status == SubscriptionStatus.CANCELED) {
            return FeatureAccess.BlockedByStatus(subscription.status)
        }
        if (includes(feature)) return FeatureAccess.Granted
        val required = SubscriptionTier.cheapestIncluding(feature)
        return FeatureAccess.UpgradeRequired(
            feature = feature,
            currentTier = subscription.tier,
            requiredTier = required,
            priceDifferencePerSeat = required.monthlyPricePerSeat - subscription.tier.monthlyPricePerSeat,
        )
    }

    fun seatCheck(activeSeats: Int, additionalSeats: Int = 1): SeatAccess {
        val maxSeats = subscription.tier.maxSeats ?: return SeatAccess.Granted
        val requested = activeSeats + additionalSeats
        return if (requested > maxSeats) {
            SeatAccess.LimitReached(tier = subscription.tier, maxSeats = maxSeats, requestedSeats = requested)
        } else {
            SeatAccess.Granted
        }
    }

    fun remainingSeats(activeSeats: Int): Int? =
        subscription.tier.maxSeats?.let { (it - activeSeats).coerceAtLeast(0) }

    fun withinCalendarLimit(calendarCount: Int): Boolean = calendarCount <= quotas.maxCalendars

    fun withinAttendeeLimit(attendeeCount: Int): Boolean = attendeeCount <= quotas.maxAttendeesPerEvent

    fun aiCreditsLeft(usedThisMonth: Int): Int =
        (quotas.aiSchedulingCreditsPerMonth - usedThisMonth).coerceAtLeast(0)

    fun canUseRecurrence(): Boolean = includes(Feature.RECURRING_EVENTS)

    fun requiresAttestationLock(): Boolean = includes(Feature.ATTACHMENT_INTEGRITY_CONTROL)
}

@Serializable
enum class MemberRole(val rank: Int, val displayName: String) {
    MEMBER(0, "Member"),
    MANAGER(1, "Manager"),
    ADMIN(2, "Administrator"),
    OWNER(3, "Owner"),
    ;

    fun canManage(subject: MemberRole): Boolean = rank > subject.rank || this == OWNER
}

@Serializable
enum class MemberStatus {
    ACTIVE,
    INVITED,
    SUSPENDED,
}

@Serializable
data class Member(
    val id: String,
    val displayName: String,
    val email: String,
    val role: MemberRole = MemberRole.MEMBER,
    val status: MemberStatus = MemberStatus.ACTIVE,
    val timeZoneId: String = "Europe/Berlin",
    val hasMfa: Boolean = false,
    val devicesAttested: Boolean = false,
)

data class SeatSummary(
    val used: Int,
    val purchased: Int,
    val maxSeats: Int?,
    val isOverLimit: Boolean,
    val utilisation: Float,
    val seatsAvailableToBuy: Int?,
)

data class Workspace(
    val id: String,
    val name: String,
    val domain: String,
    val subscription: Subscription,
    val members: List<Member>,
) {
    val entitlements: Entitlements get() = subscription.entitlements()

    val activeMembers: List<Member> get() = members.filter { it.status == MemberStatus.ACTIVE }

    val pendingInvites: List<Member> get() = members.filter { it.status == MemberStatus.INVITED }

    val seats: SeatSummary
        get() {
            val used = activeMembers.size
            val maxSeats = subscription.tier.maxSeats
            return SeatSummary(
                used = used,
                purchased = subscription.seats,
                maxSeats = maxSeats,
                isOverLimit = maxSeats != null && used > maxSeats,
                utilisation = if (subscription.seats == 0) 0f else used.toFloat() / subscription.seats,
                seatsAvailableToBuy = maxSeats?.let { (it - subscription.seats).coerceAtLeast(0) },
            )
        }

    val mfaCoverage: Float
        get() = if (members.isEmpty()) 0f else members.count { it.hasMfa }.toFloat() / members.size

    val attestedDeviceCoverage: Float
        get() = if (members.isEmpty()) 0f else members.count { it.devicesAttested }.toFloat() / members.size

    fun canInvite(): SeatAccess = entitlements.seatCheck(activeSeats = members.size)

    fun invite(member: Member): InviteResult {
        if (members.any { it.email.equals(member.email, ignoreCase = true) }) {
            return InviteResult.DuplicateEmail(member.email)
        }
        return when (val access = canInvite()) {
            is SeatAccess.Granted -> InviteResult.Success(
                copy(members = members + member.copy(status = MemberStatus.INVITED)),
            )

            is SeatAccess.LimitReached -> InviteResult.SeatLimit(access)
        }
    }

    fun changeRole(memberId: String, role: MemberRole): Workspace =
        copy(members = members.map { if (it.id == memberId) it.copy(role = role) else it })

    fun activate(memberId: String): Workspace =
        copy(members = members.map { if (it.id == memberId) it.copy(status = MemberStatus.ACTIVE) else it })

    fun suspend(memberId: String): Workspace =
        copy(members = members.map { if (it.id == memberId) it.copy(status = MemberStatus.SUSPENDED) else it })

    fun upgrade(tier: SubscriptionTier, seats: Int = subscription.seats): Workspace =
        copy(subscription = subscription.upgradeTo(tier = tier, seats = seats))

    fun withSubscription(subscription: Subscription): Workspace = copy(subscription = subscription)
}

sealed interface InviteResult {
    data class Success(val workspace: Workspace) : InviteResult

    data class DuplicateEmail(val email: String) : InviteResult

    data class SeatLimit(val access: SeatAccess.LimitReached) : InviteResult
}
