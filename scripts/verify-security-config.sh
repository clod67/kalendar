#!/usr/bin/env bash
# Fails the build when the security posture of the app regresses.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
failures=0

require() {
  local description="$1" pattern="$2" file="$3"
  if grep -qE "$pattern" "$root/$file"; then
    echo "ok      $description"
  else
    echo "FAILED  $description ($file)"
    failures=$((failures + 1))
  fi
}

require "release policy requires strong integrity" \
  'requiredLevel: AttestationLevel = AttestationLevel\.STRONG' \
  'core/attestation/src/main/kotlin/com/kalendar/core/attestation/AttestationPolicy.kt'

require "release policy fails closed" \
  'failOpenOnServiceError: Boolean = false' \
  'core/attestation/src/main/kotlin/com/kalendar/core/attestation/AttestationPolicy.kt'

require "bootloader gate is enforced by default" \
  'blockUnlockedBootloader: Boolean = true' \
  'core/attestation/src/main/kotlin/com/kalendar/core/attestation/AttestationPolicy.kt'

require "release builds enable strict integrity" \
  'buildConfigField\("boolean", "STRICT_INTEGRITY", "true"\)' \
  'app/build.gradle.kts'

require "root promo is limited to non-strict builds" \
  'promoEnabled: Boolean = !BuildConfig\.STRICT_INTEGRITY' \
  'app/src/main/java/com/kalendar/AppContainer.kt'

require "root promo grant window is one minute" \
  'DURATION_SECONDS: Long = 60' \
  'core/billing/src/main/kotlin/com/kalendar/core/billing/Promo.kt'

if [ "$failures" -ne 0 ]; then
  echo "Security configuration check failed with $failures issue(s)." >&2
  exit 1
fi

echo "Security configuration check passed."
