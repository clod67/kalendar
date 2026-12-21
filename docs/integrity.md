# Device attestation

Kalendar refuses to handle workspace calendar data on devices it cannot trust. The gate combines
an offline probe with a Google-signed Play Integrity verdict and fails closed.

## Flow

```
MainActivity
   └─ IntegrityGate.verify()
        ├─ DeviceSignals (LocalIntegrityProbe, no network, ~ms)
        │    bootloader / verified boot / root artifacts / hooks / emulator / debuggable
        ├─ PlayIntegrityClient (Standard API)
        │    prepareIntegrityToken(cloudProjectNumber) → provider (≈1 h TTL)
        │    provider.request(requestHash = base64url(sha256(nonce)))
        └─ IntegrityVerifier (our backend)
             POST /v1/integrity/verify {requestHash, token}
             → deviceRecognitionVerdict / appRecognitionVerdict / appLicensingVerdict
   └─ PolicyEvaluator.evaluate(signals, evidence, policy, now)
        → AttestationDecision{allowed, level, reason, details}
```

`IntegrityGateState.Blocked` renders `IntegrityBlockedScreen` with the denial code and every signal
that contributed to it; `Allowed` renders the app. Retry re-runs the whole chain.

## Why the Standard API

`com.google.android.play:integrity:1.4.0` offers two flavours:

- **Classic** (`IntegrityManagerFactory.create`) — returns a token you must decode server-side and
  can trigger a Play-provided dialog.
- **Standard** (`IntegrityManagerFactory.createStandard`) — pre-warms a token provider and issues
  tokens with far lower latency, which is what an app that gates its own startup needs.

`PlayIntegrityClient` warms the provider on cold start, re-prepares it when the provider is stale
(`INTEGRITY_TOKEN_PROVIDER_INVALID` or after 45 minutes), and retries exactly once.

The request hash must be `base64url(sha256(nonce))` without padding for the Standard API; the raw
hex form is rejected. Each check uses a fresh 32-byte nonce from `SecureRandom`.

## Backend contract

The app never inspects the token. It posts it to the verification service:

```http
POST /v1/integrity/verify
Content-Type: application/json

{ "requestHash": "i7b3…", "token": "eyJhbGciOi…" }
```

```json
{
  "deviceRecognitionVerdict": ["MEETS_DEVICE_INTEGRITY", "MEETS_STRONG_INTEGRITY"],
  "appRecognitionVerdict": "PLAY_RECOGNIZED",
  "accountDetails": { "appLicensingVerdict": "LICENSED" },
  "evaluatedAt": 1763664000,
  "sdkVersion": 35,
  "packageName": "com.kalendar"
}
```

The service decrypts the token with the Play Integrity server API (service account with the
`playintegrity` scope):

```bash
curl -sS -X POST \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  "https://playintegrity.googleapis.com/v1/com.kalendar:decodeIntegrityToken" \
  -d '{"integrity_token":"eyJhbGciOi…"}'
```

Then it must:

1. compare `requestDetails.requestHash` with the `requestHash` it issued — this binds the token to
   the current session and blocks replay;
2. reject tokens whose `requestPackageName` is not `com.kalendar`;
3. forward the verdicts, not the token.

`HttpIntegrityVerifier` implements the client half; `PermissiveVerifier` is a local stand-in for
development.

## Verdicts and policy

| Field | Meaning | Policy switch |
|-------|---------|---------------|
| `deviceRecognitionVerdict` | `MEETS_BASIC_INTEGRITY`, `MEETS_DEVICE_INTEGRITY`, `MEETS_STRONG_INTEGRITY` | `requiredLevel` |
| `appRecognitionVerdict` | `PLAY_RECOGNIZED`, `UNRECOGNIZED_VERSION`, `UNEVALUATED` | `requirePlayRecognizedApp` |
| `accountDetails.appLicensingVerdict` | `LICENSED`, `UNLICENSED`, `UNEVALUATED` | `requireLicensedApp` |

`AttestationPolicy()` is the strict default: strong integrity required, bootloader/root/emulator/
hooking gates on, Play-recognised and licensed required, fail closed, six-hour verdict TTL.

`AttestationPolicy.forBuild(strict = false)` relaxes the Play-side rules for local development but
keeps the bootloader gate, so an unlocked device still cannot run the app while you iterate.

Denial reasons are user-facing (`DenialReason`): each carries a stable `code`, a headline and an
explanation, and they are surfaced verbatim in the blocked screen and the Security tab.

## Local signals

| Signal | Source | Blocks with |
|--------|--------|-------------|
| Verified boot state | `ro.boot.verifiedbootstate` (`green`/`yellow`/`orange`/`red`) | `verified_boot_tampered` |
| Bootloader lock | `ro.boot.flash.locked == 0` | `bootloader_unlocked` |
| Build tags | `Build.TAGS` contains `test-keys` | `debuggable_build` |
| Debuggable flag | `ApplicationInfo.FLAG_DEBUGGABLE` | `debuggable_build` |
| su binaries | 11 well-known paths, executable check | `root_detected` |
| Root managers | Magisk paths, busybox, `ro.debuggable`, `ro.secure=0` | `root_detected` |
| Hooking | Xposed/Frida classes, `/data/local/tmp/frida-server`, maps scan | `hooking_framework` |
| Emulator | fingerprint/model/product/hardware heuristics | `device_emulator` |

Local signals are advisory: an attacker with kernel-level control can spoof them. The Play
Integrity verdict is the authoritative part, which is why strict builds require it and fail closed
when it is unavailable.

## Root probe

`RootAccessProbe.probe(environment, executeSu, forceSuExecution)` takes a `RootEnvironment`
(`exists`, `isExecutable`, `getProperty`, `runSu`) so it can be exercised by unit tests:

- `executeSu = false` — passive scan (used by `LocalIntegrityProbe` at startup, never prompts);
- `executeSu = true` — runs `su -c id` once when artifacts are present, `uid=0` means root was
  actually granted;
- `forceSuExecution = true` — used by the root promo button, which is an explicit user action.

`AndroidRootEnvironment` implements the interface with a 4-second timeout and kills the process if
the superuser prompt is ignored.

## Release checklist

1. Set the cloud project number: `-Pkalendar.integrity.cloudProjectNumber=…`.
2. Deploy the verification endpoint and set `-Pkalendar.integrity.backendBaseUrl=…`.
3. Link the app's package name and signing certificate in Play Console.
4. Keep `STRICT_INTEGRITY=true` for release builds (`app/build.gradle.kts`).
5. Run `./scripts/verify-security-config.sh`; CI runs it on every push.

## Testing

- Unit tests exercise `PolicyEvaluator` and `RootAccessProbe` with fake signals, covering every
  denial reason, stale verdicts, weak verdicts, fail-open/fail-closed behaviour and the release
  policy defaults.
- On a device with an unlocked bootloader the app must stop at the blocked screen with
  `bootloader_unlocked`; on a stock device it must reach the calendar.
- Emulators only pass with a non-strict build.
