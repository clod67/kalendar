# Subscriptions and entitlements

Everything commercial lives in `:core:billing` as pure Kotlin, so pricing and gating rules are
unit tested without an emulator.

## Plan matrix

| Plan | Rank | $/seat/mo | Max seats | Trial | Calendars | Attendees/event | AI credits | Audit log |
|------|-----:|----------:|----------:|------:|----------:|----------------:|-----------:|----------:|
| Starter | 0 | 0 | 3 | — | 2 | 5 | 0 | 7 d |
| Plus | 1 | 6 | 10 | 14 d | 10 | 20 | 0 | 30 d |
| Pro | 2 | 14 | 30 | 14 d | 25 | 100 | 100 | 90 d |
| Team | 3 | 24 | 100 | 30 d | 100 | 250 | 500 | 180 d |
| Enterprise | 4 | 39 | 500 | 30 d | 500 | 500 | 2 500 | 365 d |
| Enterprise+ | 5 | 59 | unlimited | 30 d | 10 000 | 5 000 | 10 000 | 3 650 d |

All 30 features (`Feature`) are grouped by category: calendars, scheduling, administration,
security & compliance, platform, support. Feature sets are cumulative — `SubscriptionTierCatalogTest`
asserts that each plan includes everything from the plan below it, so a regression is a red build.

Entry points worth remembering:

| Feature | First plan |
|---------|-----------|
| Shared team calendars | Starter |
| Google/Microsoft sync, recurrence, reminders, multi-timezone | Plus |
| Room booking, availability polls, AI scheduling, analytics | Pro |
| Multi-workspace, delegation, working-hour policies, public API | Team |
| SSO, SCIM, audit log, MFA, IP allowlist, attestation lock, compliance export | Enterprise |
| Data residency, custom branding, dedicated tenant, named CSM | Enterprise+ |

## Pricing

`PlanCatalog.quote(tier, cycle, seats)` returns a `PriceQuote`:

- monthly: `perSeat × seats`
- annual: `perSeat × seats × 10` (two free months, 16 % off the list price)
- `effectivePerSeatPerMonth` normalises annual totals to a monthly figure for the UI.

`PlanCatalog.proration(current, targetTier, daysRemaining, daysInCycle)` returns a `ProrationQuote`
with the unused-time credit, the new-plan charge and the amount due now. A downgrade yields
`isCredit = true`; `Money` supports negative values for exactly this case.

## Entitlements

```kotlin
val entitlements = repository.entitlements()          // effective plan, grants applied
entitlements.check(Feature.SSO_SAML)                  // Granted / UpgradeRequired / BlockedByStatus
entitlements.seatCheck(activeSeats = 9)               // Granted / LimitReached(maxSeats)
entitlements.remainingSeats(activeSeats = 9)          // null when unlimited
entitlements.quotas                                   // numeric limits
```

`UpgradeRequired` carries the cheapest plan that contains the feature and the price delta per seat,
so the UI can render "Upgrade to Pro (+$8/seat)" without hard-coding the matrix.

Seat rules:

- `Subscription.withSeats` and `Workspace.upgrade` clamp to the plan ceiling.
- `Workspace.invite` returns `InviteResult.SeatLimit` instead of silently oversubscribing.
- `Entitlements.seatCheck` is plan-aware and unlimited on Enterprise+.

## Tier grants (campaigns)

`TierGrant(tier, grantedAt, expiresAt)` is a time-boxed upgrade that never touches the purchased
subscription. `Subscription.withActiveGrants(grants, now)` applies the highest active grant and
ignores grants that would downgrade a paid plan.

The root campaign uses it:

```kotlin
RootPromo.grant(now)      // Pro for exactly 60 seconds
```

`RootPromo.DURATION_SECONDS = 60` and `RootPromo.CAMPAIGN_ID = "root-60"` are asserted by
`RootPromoTest` and by the CI security guard.

## Persistence

The app stores a `AppSnapshot` (events, calendars, members, plan id, seats, billing cycle, promo
claim) as JSON in `filesDir/kalendar-state.json`. Unknown keys are ignored so older snapshots keep
loading after a schema change; `java.time` values are serialised through the custom serialisers in
`:core:calendar`.

## Adding a plan

1. Add the entry to `SubscriptionTier` with its rank, price, seats, quotas and features.
2. Extend the tests in `SubscriptionTierCatalogTest` if the matrix changes shape.
3. Nothing else: the paywall, the plan ladder and the guards are generated from the enum.
