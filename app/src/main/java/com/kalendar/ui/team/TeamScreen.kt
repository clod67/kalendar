package com.kalendar.ui.team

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kalendar.core.billing.Feature
import com.kalendar.core.billing.Member
import com.kalendar.core.billing.MemberRole
import com.kalendar.core.billing.MemberStatus
import com.kalendar.ui.TeamViewModel
import com.kalendar.ui.components.AccentButton
import com.kalendar.ui.components.Avatar
import com.kalendar.ui.components.BulletRow
import com.kalendar.ui.components.GlassCard
import com.kalendar.ui.components.GhostButton
import com.kalendar.ui.components.ScreenBackground
import com.kalendar.ui.components.StatTile
import com.kalendar.ui.components.TierPill
import com.kalendar.ui.theme.Amber
import com.kalendar.ui.theme.Mint
import com.kalendar.ui.theme.Outline
import com.kalendar.ui.theme.Rose
import com.kalendar.ui.theme.SurfaceCard
import com.kalendar.ui.theme.SurfaceRaised
import com.kalendar.ui.theme.TextMuted
import com.kalendar.ui.theme.TextPrimary
import com.kalendar.ui.theme.TextSecondary
import com.kalendar.ui.theme.Violet

@Composable
fun TeamScreen(
    state: TeamViewModel.UiState,
    onInvite: (String, String, MemberRole) -> Unit,
    onChangeRole: (String, MemberRole) -> Unit,
    onClearMessage: () -> Unit,
) {
    var showInvite by remember { mutableStateOf(false) }
    var roleTarget by remember { mutableStateOf<Member?>(null) }

    ScreenBackground {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 16.dp, bottom = 32.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Team", style = MaterialTheme.typography.displaySmall, color = TextPrimary)
                        Text(
                            text = "${state.workspace.name} · ${state.workspace.domain}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                    TierPill(tier = state.entitlements.tier)
                }
            }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Seats",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            Text(
                                text = "${state.seats.used} active · ${state.pendingInvites} pending · ${state.seats.purchased} purchased",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                            )
                        }
                        Text(
                            text = state.seats.maxSeats?.let { "${state.seats.used}/$it" } ?: "${state.seats.used}/∞",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (state.seats.isOverLimit) Rose else Mint,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { state.seats.utilisation.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = if (state.seats.isOverLimit) Rose else Violet,
                        trackColor = SurfaceRaised,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile(
                            label = "MFA",
                            value = "${(state.workspace.mfaCoverage * 100).toInt()}%",
                            accent = Mint,
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            label = "Attested",
                            value = "${(state.workspace.attestedDeviceCoverage * 100).toInt()}%",
                            accent = Violet,
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            label = "Plan max",
                            value = state.seats.maxSeats?.toString() ?: "∞",
                            accent = Amber,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    AccentButton(
                        text = "Invite member",
                        onClick = { showInvite = true },
                        icon = Icons.Rounded.Add,
                    )
                }
            }

            if (state.message != null) {
                item {
                    GlassCard(accent = Amber) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            GhostButton(text = "OK", onClick = onClearMessage)
                        }
                    }
                }
            }

            item {
                GlassCard {
                    Text(
                        text = "People",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Tap a person to change their role",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                    if (!state.entitlements.includes(Feature.SSO_SAML)) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "SSO and SCIM arrive with Enterprise",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                            )
                        }
                    }
                }
            }

            items(state.workspace.members, key = { it.id }) { member ->
                MemberRow(member = member, onClick = { roleTarget = member })
            }

            item {
                GlassCard(accent = Violet) {
                    Text(
                        text = "Security posture",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    BulletRow(
                        "MFA coverage ${(state.workspace.mfaCoverage * 100).toInt()}% of ${state.workspace.members.size} members",
                        accent = Mint,
                    )
                    BulletRow(
                        "Attestation-locked clients: " +
                            (if (state.entitlements.requiresAttestationLock()) "enforced" else "not in this plan"),
                        accent = if (state.entitlements.requiresAttestationLock()) Mint else TextMuted,
                        live = state.entitlements.requiresAttestationLock(),
                    )
                    BulletRow(
                        "Audit retention ${state.entitlements.quotas.auditRetentionDays} days",
                        accent = Violet,
                    )
                }
            }
        }
    }

    if (showInvite) {
        InviteDialog(
            onDismiss = { showInvite = false },
            onInvite = { name, email, role ->
                onInvite(name, email, role)
                showInvite = false
            },
        )
    }

    roleTarget?.let { member ->
        RoleDialog(
            member = member,
            onDismiss = { roleTarget = null },
            onSelect = { role ->
                onChangeRole(member.id, role)
                roleTarget = null
            },
        )
    }
}

@Composable
private fun MemberRow(member: Member, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceCard.copy(alpha = 0.9f))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val initials = member.displayName.split(" ").mapNotNull { it.firstOrNull()?.toString() }.take(2).joinToString("")
        Avatar(
            initials = initials,
            accent = when (member.role) {
                MemberRole.OWNER -> Amber
                MemberRole.ADMIN -> Violet
                MemberRole.MANAGER -> Mint
                MemberRole.MEMBER -> TextSecondary
            },
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = member.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Text(
                text = member.email,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                maxLines = 1,
            )
        }
        if (member.hasMfa) {
            Icon(
                Icons.Rounded.Verified,
                contentDescription = "MFA enabled",
                tint = Mint,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        if (member.devicesAttested) {
            Icon(
                Icons.Rounded.PhoneAndroid,
                contentDescription = "Attested device",
                tint = Violet,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    if (member.status == MemberStatus.ACTIVE) {
                        Color.White.copy(alpha = 0.06f)
                    } else {
                        Amber.copy(alpha = 0.14f)
                    },
                )
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(
                text = if (member.status == MemberStatus.ACTIVE) member.role.displayName else "Invited",
                style = MaterialTheme.typography.labelSmall,
                color = if (member.status == MemberStatus.ACTIVE) TextSecondary else Amber,
            )
        }
    }
}

@Composable
private fun InviteDialog(onDismiss: () -> Unit, onInvite: (String, String, MemberRole) -> Unit) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(MemberRole.MEMBER) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceRaised,
        title = { Text("Invite to workspace", color = TextPrimary) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Violet,
                        unfocusedBorderColor = Outline,
                        focusedLabelColor = Violet,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Work email") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Violet,
                        unfocusedBorderColor = Outline,
                        focusedLabelColor = Violet,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                )
                Spacer(Modifier.height(14.dp))
                Text("Role", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(MemberRole.MEMBER, MemberRole.MANAGER, MemberRole.ADMIN).forEach { option ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (role == option) Violet.copy(alpha = 0.2f) else SurfaceCard)
                                .border(
                                    1.dp,
                                    if (role == option) Violet else Outline,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { role = option }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = option.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (role == option) TextPrimary else TextMuted,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onInvite(name, email, role) }) {
                Text("Send invite", color = Violet)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextMuted)
            }
        },
    )
}

@Composable
private fun RoleDialog(member: Member, onDismiss: () -> Unit, onSelect: (MemberRole) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceRaised,
        title = { Text(member.displayName, color = TextPrimary) },
        text = {
            Column {
                Text(
                    text = "Current role: ${member.role.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
                Spacer(Modifier.height(10.dp))
                MemberRole.entries.forEach { role ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (role == member.role) Violet.copy(alpha = 0.16f) else Color.Transparent,
                            )
                            .clickable { onSelect(role) }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                    ) {
                        Text(
                            text = role.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Violet)
            }
        },
    )
}
