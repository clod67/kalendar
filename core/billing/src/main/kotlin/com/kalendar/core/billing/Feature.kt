package com.kalendar.core.billing

enum class Feature(
    val displayName: String,
    val description: String,
    val category: FeatureCategory,
) {
    SHARED_TEAM_CALENDARS(
        displayName = "Shared team calendars",
        description = "Publish one calendar per squad and subscribe to each other's availability.",
        category = FeatureCategory.CALENDARS,
    ),
    CALENDAR_SYNC(
        displayName = "Google & Microsoft sync",
        description = "Two-way sync with Google Workspace and Microsoft 365.",
        category = FeatureCategory.CALENDARS,
    ),
    RECURRING_EVENTS(
        displayName = "Recurring events",
        description = "Daily, weekly, monthly and yearly rules with exceptions.",
        category = FeatureCategory.CALENDARS,
    ),
    CUSTOM_REMINDERS(
        displayName = "Custom reminders",
        description = "Unlimited reminder offsets per event, per attendee.",
        category = FeatureCategory.CALENDARS,
    ),
    MULTI_TIMEZONE(
        displayName = "Multi-timezone scheduling",
        description = "Every event renders in the attendee's own timezone.",
        category = FeatureCategory.CALENDARS,
    ),
    ROOM_BOOKING(
        displayName = "Room & resource booking",
        description = "Book meeting rooms, desks and equipment with conflict guards.",
        category = FeatureCategory.SCHEDULING,
    ),
    AVAILABILITY_POLLS(
        displayName = "Availability polls",
        description = "Find the best slot across attendees without email ping-pong.",
        category = FeatureCategory.SCHEDULING,
    ),
    AI_SCHEDULING(
        displayName = "AI scheduling assistant",
        description = "Auto-plans focus blocks and resolves conflicts from natural language.",
        category = FeatureCategory.SCHEDULING,
    ),
    WORKING_HOURS_POLICIES(
        displayName = "Working hours & focus policies",
        description = "Company-wide quiet hours, focus time and meeting caps.",
        category = FeatureCategory.SCHEDULING,
    ),
    TEAM_WORKSPACES(
        displayName = "Multi-workspace tenancy",
        description = "Separate workspaces per department, brand or client.",
        category = FeatureCategory.ADMIN,
    ),
    DELEGATED_ACCESS(
        displayName = "Assistant delegation",
        description = "Executives can delegate calendar management to their assistants.",
        category = FeatureCategory.ADMIN,
    ),
    AUDIT_LOG(
        displayName = "Audit log",
        description = "Immutable trail of every event, permission and export change.",
        category = FeatureCategory.SECURITY,
    ),
    SSO_SAML(
        displayName = "SSO (SAML 2.0 / OIDC)",
        description = "Sign in with Okta, Entra ID, Google Workspace or any IdP.",
        category = FeatureCategory.SECURITY,
    ),
    SCIM_PROVISIONING(
        displayName = "SCIM provisioning",
        description = "Automated user lifecycle from your identity provider.",
        category = FeatureCategory.SECURITY,
    ),
    MFA_ENFORCEMENT(
        displayName = "MFA enforcement",
        description = "Require hardware keys or passkeys for the whole workspace.",
        category = FeatureCategory.SECURITY,
    ),
    IP_ALLOWLIST(
        displayName = "IP allowlist",
        description = "Restrict workspace access to corporate networks.",
        category = FeatureCategory.SECURITY,
    ),
    ATTACHMENT_INTEGRITY_CONTROL(
        displayName = "Attestation-locked clients",
        description = "Block clients on rooted or bootloader-unlocked devices.",
        category = FeatureCategory.SECURITY,
    ),
    PUBLIC_API(
        displayName = "Public API",
        description = "REST + webhooks for scheduling and reporting automation.",
        category = FeatureCategory.PLATFORM,
    ),
    ANALYTICS(
        displayName = "Meeting analytics",
        description = "Meeting load, focus time and room utilisation dashboards.",
        category = FeatureCategory.PLATFORM,
    ),
    DATA_RESIDENCY(
        displayName = "Data residency",
        description = "Pin workspace data to the EU, US or APAC region of your choice.",
        category = FeatureCategory.PLATFORM,
    ),
    COMPLIANCE_EXPORT(
        displayName = "Compliance export",
        description = "Bulk export of calendar data for legal hold and eDiscovery.",
        category = FeatureCategory.PLATFORM,
    ),
    CUSTOM_BRANDING(
        displayName = "Custom branding",
        description = "Your logo, colours and domain on the scheduling pages.",
        category = FeatureCategory.PLATFORM,
    ),
    DEDICATED_TENANT(
        displayName = "Dedicated tenant",
        description = "Single-tenant infrastructure with private networking.",
        category = FeatureCategory.PLATFORM,
    ),
    NAMED_CSM(
        displayName = "Named success manager",
        description = "A dedicated CSM plus quarterly business reviews.",
        category = FeatureCategory.SUPPORT,
    ),
    UPTIME_SLA(
        displayName = "Uptime SLA",
        description = "Contractual availability with service credits.",
        category = FeatureCategory.SUPPORT,
    ),
}

enum class FeatureCategory(val displayName: String) {
    CALENDARS("Calendars"),
    SCHEDULING("Scheduling"),
    ADMIN("Administration"),
    SECURITY("Security & compliance"),
    PLATFORM("Platform"),
    SUPPORT("Support"),
}

data class Quotas(
    val maxCalendars: Int,
    val maxAttendeesPerEvent: Int,
    val maxRemindersPerEvent: Int,
    val aiSchedulingCreditsPerMonth: Int,
    val auditRetentionDays: Int,
    val maxWebhooks: Int,
    val meetingHistoryDays: Int,
)
