# Kalendar

A B2B SaaS calendar for Android, built with Kotlin and Jetpack Compose: month grid, agenda,
recurring events, per-seat subscription plans, workspace administration, and a Play Integrity
attestation gate that refuses to run on rooted or bootloader-unlocked devices.

| | |
|---|---|
| Platform | Android 8.0+ (API 26), `compileSdk` 35 |
| UI | Jetpack Compose + Material 3, custom dark theme |
| Language | Kotlin 2.0, coroutines, `kotlinx.serialization` |
| Modules | `:app`, `:core:calendar`, `:core:billing`, `:core:attestation` |
| Build | Gradle 8.9, AGP 8.7, JDK 17, R8 + resource shrinking |
| CI | GitHub Actions: tests, lint, debug/release APK, security-config guard |

## What is inside

**Calendar** (`:core:calendar`, pure Kotlin)
- Event model with attendees, RSVP, visibility, reminders and all-day spans.
- Recurrence engine: daily / weekly / monthly / yearly, `interval`, `byDay`, `count`, `until`,
  exception dates, month-length clamping, DST-safe wall-clock times.
- Month grid factory (configurable week start, leading/trailing days, today marker).
- Agenda builder (multi-day span handling, timeline fractions for a day view).
- Conflict detector (sweep line over overlapping occurrences).
- Event validation against plan limits, with JVM tests for every rule.

**Plans & entitlements** (`:core:billing`, pure Kotlin)
- Six cumulative plans: Starter, Plus, Pro, Team, Enterprise, Enterprise+.
- 30 feature flags, quotas per plan, seat ceilings, per-seat monthly pricing, annual cycle with two
  free months, proration quotes for upgrades and downgrades, seat-limit enforcement, workspace
  membership with roles, and time-boxed tier grants for campaigns.

**Attestation** (`:core:attestation`, Android library)
- Local tamper probe: verified boot state, `ro.boot.flash.locked`, `test-keys`, root manager
  artifacts, `su` binaries, hooking frameworks, emulator heuristics.
- Play Integrity **Standard API** client (token provider warm-up, provider expiry handling,
  `requestHash` binding, error-code mapping).
- Backend verifier contract and fail-closed/fail-open policy engine.
- Root detection with an injectable environment, so the logic is unit tested without a device.

**App** (`:app`)
- Attestation splash → gate → app, with a dedicated blocked screen that shows the denial code and
  the signals that triggered it.
- Calendar tab: month grid with per-day event dots, agenda for the selected day, conflict badge,
  event editor with plan-aware limits (recurring events lock below Plus).
- Team tab: seats, utilisation, MFA/attestation coverage, invites that respect the seat ceiling.
- Plans tab: billing-cycle toggle, six plan cards with quotes and highlights, plan switching, and
  the root promo banner.
- Security tab: required verdict level, every policy switch, device signals, Play Integrity verdicts.

## The root promo

The Plans tab carries a limited-time campaign: **one minute of Pro for granting root access**.

- The banner is only shown in non-strict builds (`promoEnabled = !BuildConfig.STRICT_INTEGRITY`).
- *Check root access* runs `su -c id` through `RootAccessProbe` (4 s timeout, never retried in the
  background) and inspects the usual root artifacts.
- No root → nothing is granted, the banner stays and explains why.
- Root granted → `RootPromo.grant(now)` produces a 60-second `TierGrant`, the purchased plan is
  untouched, the effective plan becomes Pro for exactly `00:60` with a live countdown, and the
  banner disappears permanently (`rootPromoClaimed` is persisted).
- When the window closes the effective plan falls back to the purchased one; a grant can never
  downgrade a higher plan.

Strict (release) builds never render the promo: those builds refuse to start on rooted devices at
all, so the campaign would be unreachable and would contradict the attestation gate. The guard
script in `scripts/verify-security-config.sh` keeps that invariant in CI.

## Plans

| # | Plan | $ / seat / month | Seats | Headline |
|---|------|-----------------:|------:|----------|
| 0 | Starter | 0 | 3 | Shared team calendars |
| 1 | Plus | 6 | 10 | Google/Microsoft sync, recurrence, custom reminders, multi-timezone |
| 2 | Pro | 14 | 30 | Room booking, availability polls, AI scheduling, analytics |
| 3 | Team | 24 | 100 | Multi-workspace, delegation, working-hour policies, public API |
| 4 | Enterprise | 39 | 500 | SSO, SCIM, audit log, MFA, IP allowlist, attestation lock, compliance export, SLA |
| 5 | Enterprise+ | 59 | unlimited | Data residency, custom branding, dedicated tenant, named CSM, 99.99% |

Annual billing charges ten months for twelve. Upgrades are prorated by remaining cycle days.
Feature sets are cumulative, and a unit test fails the build if a plan silently loses a feature.

## Build

```bash
# JDK 17 and the Android SDK (platform 35, build-tools 35) are required
./gradlew test                 # JVM unit tests for all modules
./gradlew :app:lintDebug       # Android lint (aborts on errors)
./gradlew :app:assembleDebug   # debug APK
./gradlew :app:assembleRelease # R8 + resource shrinking
```

The Play Integrity cloud project number and the verification backend are injected as Gradle
properties, so no secrets live in the repository:

```bash
./gradlew :app:assembleRelease \
  -Pkalendar.integrity.cloudProjectNumber=123456789012 \
  -Pkalendar.integrity.backendBaseUrl=https://integrity.example.com
```

Without them the app still runs: non-strict builds perform local checks only, strict builds fail
closed with `integrity_unavailable`.

Signed releases read the keystore from the environment (`KALENDAR_KEYSTORE_FILE`,
`KALENDAR_KEYSTORE_PASSWORD`, `KALENDAR_KEY_ALIAS`, `KALENDAR_KEY_PASSWORD`); if the file is absent
the release APK is simply left unsigned.

## Continuous integration

`.github/workflows/android.yml` runs on every push and pull request:

1. unit tests for all four modules,
2. Android lint for the app,
3. debug and release (R8) APK builds, uploaded as artifacts,
4. the security-configuration guard,
5. on `v*` tags: a signed release built from repository secrets, verified with `apksigner`.

## Documentation

- [`docs/integrity.md`](docs/integrity.md) — how the attestation gate and the Play Integrity flow work.
- [`docs/subscriptions.md`](docs/subscriptions.md) — plan matrix, pricing and entitlement rules.

## Layout

```
app/                       Compose UI, view models, seed data, persistence
core/calendar/             events, recurrence, month grid, agenda, conflicts
core/billing/              plans, features, quotas, pricing, seats, promo grants
core/attestation/          device signals, root probe, Play Integrity, policy, gate
docs/                      integrity and subscription documentation
scripts/                   CI guards
```
