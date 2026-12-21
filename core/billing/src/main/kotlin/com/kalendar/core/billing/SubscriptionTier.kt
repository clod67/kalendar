package com.kalendar.core.billing

/**
 * The six commercial plans offered by Kalendar. Feature sets are cumulative: every plan includes
 * everything from the plans below it (enforced by `SubscriptionTierCatalogTest`).
 */
enum class SubscriptionTier(
    val rank: Int,
    val id: String,
    val displayName: String,
    val tagline: String,
    val monthlyPricePerSeat: Money,
    val maxSeats: Int?,
    val trialDays: Int,
    val uptimeSla: String,
    val badge: String?,
    val features: Set<Feature>,
    val quotas: Quotas,
) {
    STARTER(
        rank = 0,
        id = "starter",
        displayName = "Starter",
        tagline = "One shared calendar for a small crew.",
        monthlyPricePerSeat = Money(0),
        maxSeats = 3,
        trialDays = 0,
        uptimeSla = "Community support",
        badge = null,
        features = setOf(
            Feature.SHARED_TEAM_CALENDARS,
        ),
        quotas = Quotas(
            maxCalendars = 2,
            maxAttendeesPerEvent = 5,
            maxRemindersPerEvent = 1,
            aiSchedulingCreditsPerMonth = 0,
            auditRetentionDays = 7,
            maxWebhooks = 0,
            meetingHistoryDays = 30,
        ),
    ),
    PLUS(
        rank = 1,
        id = "plus",
        displayName = "Plus",
        tagline = "For founders who live in their calendar.",
        monthlyPricePerSeat = Money(600),
        maxSeats = 10,
        trialDays = 14,
        uptimeSla = "99.5% uptime",
        badge = null,
        features = setOf(
            Feature.SHARED_TEAM_CALENDARS,
            Feature.CALENDAR_SYNC,
            Feature.RECURRING_EVENTS,
            Feature.CUSTOM_REMINDERS,
            Feature.MULTI_TIMEZONE,
        ),
        quotas = Quotas(
            maxCalendars = 10,
            maxAttendeesPerEvent = 20,
            maxRemindersPerEvent = 3,
            aiSchedulingCreditsPerMonth = 0,
            auditRetentionDays = 30,
            maxWebhooks = 0,
            meetingHistoryDays = 90,
        ),
    ),
    PRO(
        rank = 2,
        id = "pro",
        displayName = "Pro",
        tagline = "Scheduling automation for operators.",
        monthlyPricePerSeat = Money(1400),
        maxSeats = 30,
        trialDays = 14,
        uptimeSla = "99.9% uptime",
        badge = "Most popular",
        features = setOf(
            Feature.SHARED_TEAM_CALENDARS,
            Feature.CALENDAR_SYNC,
            Feature.RECURRING_EVENTS,
            Feature.CUSTOM_REMINDERS,
            Feature.MULTI_TIMEZONE,
            Feature.ROOM_BOOKING,
            Feature.AVAILABILITY_POLLS,
            Feature.AI_SCHEDULING,
            Feature.ANALYTICS,
        ),
        quotas = Quotas(
            maxCalendars = 25,
            maxAttendeesPerEvent = 100,
            maxRemindersPerEvent = 5,
            aiSchedulingCreditsPerMonth = 100,
            auditRetentionDays = 90,
            maxWebhooks = 5,
            meetingHistoryDays = 365,
        ),
    ),
    TEAM(
        rank = 3,
        id = "team",
        displayName = "Team",
        tagline = "One workspace per department, one source of truth.",
        monthlyPricePerSeat = Money(2400),
        maxSeats = 100,
        trialDays = 30,
        uptimeSla = "99.9% uptime + credits",
        badge = "Best for scale-ups",
        features = setOf(
            Feature.SHARED_TEAM_CALENDARS,
            Feature.CALENDAR_SYNC,
            Feature.RECURRING_EVENTS,
            Feature.CUSTOM_REMINDERS,
            Feature.MULTI_TIMEZONE,
            Feature.ROOM_BOOKING,
            Feature.AVAILABILITY_POLLS,
            Feature.AI_SCHEDULING,
            Feature.ANALYTICS,
            Feature.TEAM_WORKSPACES,
            Feature.DELEGATED_ACCESS,
            Feature.WORKING_HOURS_POLICIES,
            Feature.PUBLIC_API,
        ),
        quotas = Quotas(
            maxCalendars = 100,
            maxAttendeesPerEvent = 250,
            maxRemindersPerEvent = 10,
            aiSchedulingCreditsPerMonth = 500,
            auditRetentionDays = 180,
            maxWebhooks = 25,
            meetingHistoryDays = 730,
        ),
    ),
    ENTERPRISE(
        rank = 4,
        id = "enterprise",
        displayName = "Enterprise",
        tagline = "SSO, SCIM, audit log and attestation-locked clients.",
        monthlyPricePerSeat = Money(3900),
        maxSeats = 500,
        trialDays = 30,
        uptimeSla = "99.9% uptime + credits",
        badge = null,
        features = setOf(
            Feature.SHARED_TEAM_CALENDARS,
            Feature.CALENDAR_SYNC,
            Feature.RECURRING_EVENTS,
            Feature.CUSTOM_REMINDERS,
            Feature.MULTI_TIMEZONE,
            Feature.ROOM_BOOKING,
            Feature.AVAILABILITY_POLLS,
            Feature.AI_SCHEDULING,
            Feature.ANALYTICS,
            Feature.TEAM_WORKSPACES,
            Feature.DELEGATED_ACCESS,
            Feature.WORKING_HOURS_POLICIES,
            Feature.PUBLIC_API,
            Feature.SSO_SAML,
            Feature.SCIM_PROVISIONING,
            Feature.AUDIT_LOG,
            Feature.MFA_ENFORCEMENT,
            Feature.IP_ALLOWLIST,
            Feature.ATTACHMENT_INTEGRITY_CONTROL,
            Feature.COMPLIANCE_EXPORT,
            Feature.UPTIME_SLA,
        ),
        quotas = Quotas(
            maxCalendars = 500,
            maxAttendeesPerEvent = 500,
            maxRemindersPerEvent = 20,
            aiSchedulingCreditsPerMonth = 2_500,
            auditRetentionDays = 365,
            maxWebhooks = 100,
            meetingHistoryDays = 1_825,
        ),
    ),
    ENTERPRISE_PLUS(
        rank = 5,
        id = "enterprise_plus",
        displayName = "Enterprise+",
        tagline = "Dedicated tenancy, data residency and a named CSM.",
        monthlyPricePerSeat = Money(5900),
        maxSeats = null,
        trialDays = 30,
        uptimeSla = "99.99% uptime + credits",
        badge = "Maximum",
        features = setOf(
            Feature.SHARED_TEAM_CALENDARS,
            Feature.CALENDAR_SYNC,
            Feature.RECURRING_EVENTS,
            Feature.CUSTOM_REMINDERS,
            Feature.MULTI_TIMEZONE,
            Feature.ROOM_BOOKING,
            Feature.AVAILABILITY_POLLS,
            Feature.AI_SCHEDULING,
            Feature.ANALYTICS,
            Feature.TEAM_WORKSPACES,
            Feature.DELEGATED_ACCESS,
            Feature.WORKING_HOURS_POLICIES,
            Feature.PUBLIC_API,
            Feature.SSO_SAML,
            Feature.SCIM_PROVISIONING,
            Feature.AUDIT_LOG,
            Feature.MFA_ENFORCEMENT,
            Feature.IP_ALLOWLIST,
            Feature.ATTACHMENT_INTEGRITY_CONTROL,
            Feature.COMPLIANCE_EXPORT,
            Feature.UPTIME_SLA,
            Feature.DATA_RESIDENCY,
            Feature.CUSTOM_BRANDING,
            Feature.DEDICATED_TENANT,
            Feature.NAMED_CSM,
        ),
        quotas = Quotas(
            maxCalendars = 10_000,
            maxAttendeesPerEvent = 5_000,
            maxRemindersPerEvent = 50,
            aiSchedulingCreditsPerMonth = 10_000,
            auditRetentionDays = 3_650,
            maxWebhooks = 1_000,
            meetingHistoryDays = 3_650,
        ),
    ),
    ;

    val isFree: Boolean get() = monthlyPricePerSeat.isZero

    val isUnlimitedSeats: Boolean get() = maxSeats == null

    val nextTier: SubscriptionTier? get() = entries.getOrNull(rank + 1)

    val previousTier: SubscriptionTier? get() = entries.getOrNull(rank - 1)

    fun includes(feature: Feature): Boolean = feature in features

    fun planIdFor(cycle: BillingCycle): String = "$id-${cycle.name.lowercase()}"

    companion object {
        fun fromId(id: String): SubscriptionTier? = entries.firstOrNull { it.id == id }

        fun cheapestIncluding(feature: Feature): SubscriptionTier =
            entries.first { it.includes(feature) }

        fun upgradesFrom(tier: SubscriptionTier): List<SubscriptionTier> =
            entries.filter { it.rank > tier.rank }
    }
}
