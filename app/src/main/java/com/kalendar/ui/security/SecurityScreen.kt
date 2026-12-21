package com.kalendar.ui.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kalendar.core.attestation.AttestationDecision
import com.kalendar.core.attestation.AttestationPolicy
import com.kalendar.ui.components.AccentButton
import com.kalendar.ui.components.BulletRow
import com.kalendar.ui.components.GlassCard
import com.kalendar.ui.components.ScreenBackground
import com.kalendar.ui.integrity.AttestationLevelBadge
import com.kalendar.ui.theme.Mint
import com.kalendar.ui.theme.TextMuted
import com.kalendar.ui.theme.TextPrimary
import com.kalendar.ui.theme.TextSecondary
import com.kalendar.ui.theme.Violet

@Composable
fun SecurityScreen(
    decision: AttestationDecision,
    policy: AttestationPolicy,
    isStrictBuild: Boolean,
    onRetry: () -> Unit,
) {
    ScreenBackground {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 16.dp, bottom = 32.dp),
        ) {
            item {
                Column {
                    Text("Security", style = MaterialTheme.typography.displaySmall, color = TextPrimary)
                    Text(
                        text = "Play Integrity attestation and device trust",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            }

            item { AttestationLevelBadge(level = decision.level) }

            item {
                GlassCard(accent = Mint) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isStrictBuild) "Strict build" else "Development build",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = if (isStrictBuild) "fails closed" else "local checks only",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isStrictBuild) Mint else TextMuted,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    BulletRow("Required verdict: ${policy.requiredLevel.label}", accent = Violet)
                    BulletRow("Bootloader gate: ${onOff(policy.blockUnlockedBootloader)}", accent = Violet)
                    BulletRow("Root gate: ${onOff(policy.blockRoot)}", accent = Violet)
                    BulletRow("Emulator gate: ${onOff(policy.blockEmulator)}", accent = Violet)
                    BulletRow("Hooking framework gate: ${onOff(policy.blockHookingFrameworks)}", accent = Violet)
                    BulletRow("Play-recognised app required: ${onOff(policy.requirePlayRecognizedApp)}", accent = Violet)
                    BulletRow("Licensing check: ${onOff(policy.requireLicensedApp)}", accent = Violet)
                    BulletRow("Fail open on service outage: ${onOff(policy.failOpenOnServiceError)}", accent = Violet)
                    BulletRow(
                        "Verdict TTL: ${policy.verdictTtlSeconds / 3600}h",
                        accent = Violet,
                        live = false,
                    )
                }
            }

            item {
                GlassCard {
                    Text(
                        text = "This device",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    if (decision.details.isEmpty()) {
                        BulletRow("no tamper signals", accent = Mint)
                    } else {
                        decision.details.take(10).forEach { detail ->
                            BulletRow(detail, accent = TextSecondary)
                        }
                    }
                }
            }

            val evidence = decision.evidence
            if (evidence != null) {
                item {
                    GlassCard {
                        Text(
                            text = "Play Integrity verdict",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Spacer(Modifier.height(6.dp))
                        evidence.deviceVerdicts.forEach { verdict ->
                            BulletRow(verdict.name, accent = Mint)
                        }
                        BulletRow("app: ${evidence.appVerdict.name}", accent = Violet, live = false)
                        BulletRow("licensing: ${evidence.licensingVerdict.name}", accent = Violet, live = false)
                        BulletRow("evaluated at ${evidence.evaluatedAtEpochSeconds}", accent = TextMuted, live = false)
                    }
                }
            }

            item {
                AccentButton(
                    text = "Re-run attestation",
                    onClick = onRetry,
                    icon = Icons.Rounded.Refresh,
                )
            }

            item {
                GlassCard {
                    Text(
                        text = "How it works",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    BulletRow("The app asks Play Integrity for a token bound to a fresh nonce", accent = Violet, live = false)
                    BulletRow("The backend decodes it with the Google API and returns the verdicts", accent = Violet, live = false)
                    BulletRow("Local bootloader, root and hooking probes fail fast before the network", accent = Violet, live = false)
                    BulletRow("Any failure keeps the app closed: no calendar data on untrusted devices", accent = Violet, live = false)
                }
            }
        }
    }
}

private fun onOff(value: Boolean): String = if (value) "on" else "off"
