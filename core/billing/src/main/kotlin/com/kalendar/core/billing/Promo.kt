package com.kalendar.core.billing

/**
 * A time-boxed tier grant. Used by growth campaigns that hand out a plan for a few minutes
 * without touching the purchased subscription.
 */
data class TierGrant(
    val tier: SubscriptionTier,
    val grantedAtEpochSeconds: Long,
    val expiresAtEpochSeconds: Long,
) {
    init {
        require(expiresAtEpochSeconds >= grantedAtEpochSeconds) { "Grant expires before it starts" }
    }

    val durationSeconds: Long get() = expiresAtEpochSeconds - grantedAtEpochSeconds

    fun isActive(nowEpochSeconds: Long): Boolean = nowEpochSeconds < expiresAtEpochSeconds

    fun remainingSeconds(nowEpochSeconds: Long): Long =
        (expiresAtEpochSeconds - nowEpochSeconds).coerceAtLeast(0)

    fun remainingLabel(nowEpochSeconds: Long): String {
        val remaining = remainingSeconds(nowEpochSeconds)
        return "%d:%02d".format(remaining / 60, remaining % 60)
    }
}

/**
 * Campaign: one minute of [SubscriptionTier.PRO] for handing the app root access.
 *
 * The campaign only exists in builds that do not enforce device attestation; strict builds block
 * rooted devices before any UI is rendered.
 */
object RootPromo {

    const val CAMPAIGN_ID: String = "root-60"

    const val DURATION_SECONDS: Long = 60

    val TIER: SubscriptionTier = SubscriptionTier.PRO

    fun grant(nowEpochSeconds: Long): TierGrant =
        TierGrant(
            tier = TIER,
            grantedAtEpochSeconds = nowEpochSeconds,
            expiresAtEpochSeconds = nowEpochSeconds + DURATION_SECONDS,
        )
}

fun Subscription.effectiveTier(grants: List<TierGrant>, nowEpochSeconds: Long): SubscriptionTier {
    val activeGrant = grants
        .filter { it.isActive(nowEpochSeconds) }
        .maxByOrNull { it.tier.rank }
        ?: return tier
    return if (activeGrant.tier.rank > tier.rank) activeGrant.tier else tier
}

fun Subscription.withActiveGrants(grants: List<TierGrant>, nowEpochSeconds: Long): Subscription {
    val effective = effectiveTier(grants, nowEpochSeconds)
    if (effective == tier) return this
    return copy(
        tier = effective,
        seats = seats.coerceIn(1, effective.maxSeats ?: Int.MAX_VALUE),
        status = SubscriptionStatus.ACTIVE,
    )
}
