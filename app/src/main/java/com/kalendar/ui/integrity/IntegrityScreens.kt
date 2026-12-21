package com.kalendar.ui.integrity

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kalendar.core.attestation.AttestationDecision
import com.kalendar.core.attestation.AttestationLevel
import com.kalendar.core.attestation.AttestationPolicy
import com.kalendar.core.attestation.DenialReason
import com.kalendar.ui.components.AccentButton
import com.kalendar.ui.components.BulletRow
import com.kalendar.ui.components.GlassCard
import com.kalendar.ui.components.ScreenBackground
import com.kalendar.ui.theme.Mint
import com.kalendar.ui.theme.Rose
import com.kalendar.ui.theme.TextMuted
import com.kalendar.ui.theme.TextPrimary
import com.kalendar.ui.theme.TextSecondary
import com.kalendar.ui.theme.Violet

@Composable
fun AttestationSplash() {
    val transition = rememberInfiniteTransition(label = "pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "alpha",
    )
    ScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(Violet.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = Violet,
                    modifier = Modifier.size(40.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Verifying this device",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Play Integrity attestation is running. Kalendar only starts on a locked, unmodified device.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            CircularProgressIndicator(
                color = Violet,
                strokeWidth = 2.dp,
                modifier = Modifier
                    .size(26.dp)
                    .alpha(alpha),
            )
        }
    }
}

@Composable
fun IntegrityBlockedScreen(
    decision: AttestationDecision,
    policy: AttestationPolicy,
    onRetry: () -> Unit,
) {
    val reason = decision.reason ?: DenialReason.INTEGRITY_UNAVAILABLE
    ScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Rose.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = Rose,
                    modifier = Modifier.size(34.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(text = reason.headline, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Spacer(Modifier.height(10.dp))
            Text(text = reason.explanation, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Spacer(Modifier.height(20.dp))
            GlassCard(accent = Rose) {
                Text(
                    text = "DENIAL CODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
                Text(
                    text = reason.code,
                    style = MaterialTheme.typography.titleMedium,
                    color = Rose,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "SIGNALS",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
                if (decision.details.isEmpty()) {
                    BulletRow("no additional signals", accent = TextMuted, live = false)
                } else {
                    decision.details.take(8).forEach { detail ->
                        BulletRow(detail, accent = Rose, live = false)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "required level: ${policy.requiredLevel.name.lowercase()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "received: ${decision.level.label.lowercase()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            AccentButton(
                text = "Retry attestation",
                onClick = onRetry,
                icon = Icons.Rounded.Refresh,
                container = Violet,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Enterprise workspaces enforce this check so calendar data never lands on a compromised device.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
        }
    }
}

@Composable
fun AttestationLevelBadge(level: AttestationLevel) {
    val accent = when (level) {
        AttestationLevel.STRONG -> Mint
        AttestationLevel.DEVICE -> Violet
        AttestationLevel.BASIC -> com.kalendar.ui.theme.Amber
        AttestationLevel.NONE -> Rose
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.12f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Shield, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text = level.label, style = MaterialTheme.typography.titleSmall, color = accent)
        Spacer(Modifier.weight(1f))
        Text(
            text = "play integrity",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
        )
    }
}
