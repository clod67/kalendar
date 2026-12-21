package com.kalendar.ui.plans

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kalendar.core.billing.BillingCycle
import com.kalendar.core.billing.Feature
import com.kalendar.core.billing.RootPromo
import com.kalendar.core.billing.SubscriptionTier
import com.kalendar.ui.PlansViewModel
import com.kalendar.ui.components.AccentButton
import com.kalendar.ui.components.BulletRow
import com.kalendar.ui.components.GlassCard
import com.kalendar.ui.components.GhostButton
import com.kalendar.ui.components.ScreenBackground
import com.kalendar.ui.components.TierPill
import com.kalendar.ui.theme.Amber
import com.kalendar.ui.theme.Ink
import com.kalendar.ui.theme.Mint
import com.kalendar.ui.theme.Outline
import com.kalendar.ui.theme.Rose
import com.kalendar.ui.theme.SurfaceCard
import com.kalendar.ui.theme.SurfaceRaised
import com.kalendar.ui.theme.TextMuted
import com.kalendar.ui.theme.TextPrimary
import com.kalendar.ui.theme.TextSecondary
import com.kalendar.ui.theme.Violet
import com.kalendar.ui.theme.VioletSoft

@Composable
fun PlansScreen(
    state: PlansViewModel.UiState,
    onCycleChange: (BillingCycle) -> Unit,
    onUpgrade: (SubscriptionTier) -> Unit,
    onCheckRoot: () -> Unit,
    onDismissFeedback: () -> Unit,
) {
    ScreenBackground {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 16.dp, bottom = 32.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Plans",
                            style = MaterialTheme.typography.displaySmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Billing per seat · ${state.purchased.seats} seats in this workspace",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                    TierPill(tier = state.effective.tier, promoLabel = state.grantLabel)
                }
            }

            item { CycleToggle(cycle = state.cycle, onChange = onCycleChange) }

            if (state.promoEnabled && !state.promoClaimed) {
                item {
                    RootPromoCard(
                        checking = state.promoChecking,
                        onCheckRoot = onCheckRoot,
                    )
                }
            }

            if (state.promoClaimed) {
                item {
                    PromoStatusRow(
                        grantLabel = state.grantLabel,
                        featuresUnlocked = state.featuresUnlocked,
                    )
                }
            }

            if (state.promoMessage != null) {
                item {
                    PromoFeedback(
                        message = state.promoMessage,
                        success = state.promoSuccess,
                        details = state.promoDetails,
                        onDismiss = onDismissFeedback,
                    )
                }
            }

            items(state.cards, key = { it.tier.id }) { card ->
                TierCardView(card = card, onUpgrade = onUpgrade)
            }

            item {
                GlassCard {
                    Text(
                        text = "Every paid plan includes full history, GDPR data processing and the " +
                            "attestation gate that keeps rooted devices out of customer data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun CycleToggle(cycle: BillingCycle, onChange: (BillingCycle) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceCard)
            .padding(4.dp),
    ) {
        BillingCycle.entries.forEach { entry ->
            val selected = entry == cycle
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) Violet else Color.Transparent)
                    .clickable { onChange(entry) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (entry == BillingCycle.ANNUAL) {
                        "${entry.displayName} · 2 months free"
                    } else {
                        entry.displayName
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) Ink else TextMuted,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun RootPromoCard(checking: Boolean, onCheckRoot: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(Mint.copy(alpha = 0.22f), Violet.copy(alpha = 0.22f)),
                ),
            )
            .border(1.dp, Mint.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .padding(18.dp),
    ) {
        Column(modifier = Modifier.animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Mint.copy(alpha = 0.2f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "LIMITED OFFER · 60 SECONDS",
                        style = MaterialTheme.typography.labelSmall,
                        color = Mint,
                    )
                }
                Spacer(Modifier.weight(1f))
                Icon(
                    imageVector = Icons.Rounded.Sell,
                    contentDescription = null,
                    tint = Mint,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "1 minute of Pro for root access ✅",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Grant Kalendar root on this device and Pro unlocks for a full minute: " +
                    "AI scheduling, room booking, analytics and recurring events.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            BulletRow("Tap the button — your superuser prompt appears")
            BulletRow("Root granted — Pro turns on with a live countdown")
            BulletRow("One claim per install, the banner disappears afterwards")
            Spacer(Modifier.height(14.dp))
            AccentButton(
                text = if (checking) "Checking for root…" else "Check root access",
                onClick = onCheckRoot,
                enabled = !checking,
                icon = Icons.Rounded.LockOpen,
                container = Mint,
            )
            if (checking) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                    color = Mint,
                    trackColor = SurfaceRaised,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Promo code ${RootPromo.CAMPAIGN_ID} · Pro is normally ${RootPromo.TIER.monthlyPricePerSeat.formatted()} per seat / month.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }
    }
}

@Composable
private fun PromoStatusRow(grantLabel: String?, featuresUnlocked: Int) {
    GlassCard(accent = if (grantLabel != null) Mint else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = null,
                tint = if (grantLabel != null) Mint else TextMuted,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (grantLabel != null) "Pro promo active · $grantLabel left" else "Root promo claimed",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Text(
                    text = if (grantLabel != null) {
                        "$featuresUnlocked extra features unlocked — enjoy them while the clock runs."
                    } else {
                        "The 60-second Pro window has ended. Your purchased plan is active again."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
        }
    }
}

@Composable
private fun PromoFeedback(message: String, success: Boolean, details: List<String>, onDismiss: () -> Unit) {
    val accent = if (success) Mint else Rose
    GlassCard(accent = accent) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = if (success) TextPrimary else Rose,
                modifier = Modifier.weight(1f),
            )
            GhostButton(text = "OK", onClick = onDismiss)
        }
        if (details.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            details.take(6).forEach { detail ->
                BulletRow(detail, accent = accent, live = false)
            }
        }
    }
}

@Composable
private fun TierCardView(card: PlansViewModel.TierCard, onUpgrade: (SubscriptionTier) -> Unit) {
    val tier = card.tier
    GlassCard(accent = if (card.isCurrent) Violet else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tier.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                )
                Text(text = tier.tagline, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
            val badge = tier.badge
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (tier == SubscriptionTier.PRO) Violet.copy(alpha = 0.18f) else Amber.copy(alpha = 0.16f))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (tier == SubscriptionTier.PRO) VioletSoft else Amber,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = tier.monthlyPricePerSeat.formatted(),
                style = MaterialTheme.typography.displaySmall,
                color = TextPrimary,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (tier.isFree) "forever" else "/ seat / month",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        Text(
            text = if (card.quote.annualSavings.isZero) {
                "${card.quote.seats} seats · ${card.quote.totalPerCycle.formatted()} per ${card.quote.cycle.displayName.lowercase()} cycle"
            } else {
                "${card.quote.seats} seats · ${card.quote.effectivePerSeatPerMonth.formatted()} effective, " +
                    "save ${card.quote.annualSavings.formatted()} a year"
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Spacer(Modifier.height(10.dp))
        card.highlights.forEach { highlight ->
            BulletRow(highlight, accent = if (card.isCurrent) Violet else Mint)
        }
        if (card.extraFeatureCount > 0) {
            Text(
                text = "+${card.extraFeatureCount} more features",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                modifier = Modifier.padding(start = 14.dp, top = 2.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${tier.maxSeats?.let { "$it seats" } ?: "Unlimited seats"} · ${tier.uptimeSla}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
            if (card.isCurrent) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Violet.copy(alpha = 0.16f))
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = "Current plan",
                        style = MaterialTheme.typography.labelLarge,
                        color = Violet,
                    )
                }
            } else {
                AccentButton(
                    text = when {
                        card.isDowngrade -> "Switch"
                        tier == SubscriptionTier.ENTERPRISE_PLUS -> "Talk to sales"
                        else -> "Upgrade"
                    },
                    onClick = { onUpgrade(tier) },
                    container = if (card.isDowngrade) SurfaceRaised else Violet,
                    modifier = Modifier.width(150.dp),
                )
            }
        }
        if (!card.isDowngrade && !card.isCurrent) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Unlocks ${card.highlights.size + card.extraFeatureCount} capabilities, billed " +
                    "${card.quote.totalPerCycle.formatted()} per ${card.quote.cycle.displayName.lowercase()}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }
    }
}

@Composable
fun TierComparisonRow(feature: Feature, included: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = feature.displayName,
            style = MaterialTheme.typography.bodySmall,
            color = if (included) TextSecondary else TextMuted,
            modifier = Modifier.weight(1f),
        )
        if (!included) {
            Icon(
                imageVector = Icons.Rounded.LockOpen,
                contentDescription = null,
                tint = Outline,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
