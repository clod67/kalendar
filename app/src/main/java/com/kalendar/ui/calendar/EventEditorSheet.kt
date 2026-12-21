package com.kalendar.ui.calendar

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kalendar.core.billing.Feature
import com.kalendar.core.calendar.engine.ValidationIssue
import com.kalendar.ui.CalendarViewModel
import com.kalendar.ui.components.AccentButton
import com.kalendar.ui.theme.Amber
import com.kalendar.ui.theme.Ink
import com.kalendar.ui.theme.Mint
import com.kalendar.ui.theme.Outline
import com.kalendar.ui.theme.SurfaceCard
import com.kalendar.ui.theme.SurfaceDeep
import com.kalendar.ui.theme.TextMuted
import com.kalendar.ui.theme.TextPrimary
import com.kalendar.ui.theme.TextSecondary
import com.kalendar.ui.theme.Violet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventEditorSheet(
    state: CalendarViewModel.UiState,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        calendarId: String,
        startHour: Int,
        startMinute: Int,
        durationMinutes: Int,
        allDay: Boolean,
        location: String,
        repeatsWeekly: Boolean,
        attendeeIds: List<String>,
    ) -> List<ValidationIssue>,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var calendarId by remember { mutableStateOf(state.calendars.keys.firstOrNull() ?: "eng") }
    var allDay by remember { mutableStateOf(false) }
    var startHour by remember { mutableIntStateOf(10) }
    var duration by remember { mutableIntStateOf(30) }
    var repeatsWeekly by remember { mutableStateOf(false) }
    var attendeeIds by remember { mutableStateOf(emptyList<String>()) }
    var issues by remember { mutableStateOf(emptyList<ValidationIssue>()) }

    val canRepeat = state.entitlements.canUseRecurrence()
    val maxAttendees = state.entitlements.quotas.maxAttendeesPerEvent

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDeep,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            Text(
                text = "New event",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
            )
            Text(
                text = "On ${state.selectedDate} · ${state.entitlements.tier.displayName} plan",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Violet,
                    unfocusedBorderColor = Outline,
                    focusedLabelColor = Violet,
                    cursorColor = Violet,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                ),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("Location") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Violet,
                    unfocusedBorderColor = Outline,
                    focusedLabelColor = Violet,
                    cursorColor = Violet,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                ),
            )
            Spacer(Modifier.height(18.dp))
            Text("Calendar", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.calendars.values.take(3).forEach { calendar ->
                    val selected = calendar.id == calendarId
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Color(calendar.colorArgb).copy(alpha = 0.22f) else SurfaceCard)
                            .border(
                                1.dp,
                                if (selected) Color(calendar.colorArgb) else Outline,
                                RoundedCornerShape(14.dp),
                            )
                            .clickable { calendarId = calendar.id }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = calendar.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) TextPrimary else TextMuted,
                            maxLines = 2,
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            ToggleRow(
                title = "All-day event",
                subtitle = "Blocks the whole day",
                checked = allDay,
                onCheckedChange = { allDay = it },
            )
            if (!allDay) {
                Spacer(Modifier.height(12.dp))
                Text("Start time", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(9, 10, 11, 14, 16, 18).forEach { hour ->
                        Chip(
                            label = "%02d:00".format(hour),
                            selected = startHour == hour,
                            onClick = { startHour = hour },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Duration", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 30, 45, 60, 90).forEach { minutes ->
                        Chip(
                            label = "${minutes}m",
                            selected = duration == minutes,
                            onClick = { duration = minutes },
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            ToggleRow(
                title = "Repeat weekly",
                subtitle = if (canRepeat) "12 occurrences" else "Requires Plus or above",
                checked = repeatsWeekly && canRepeat,
                enabled = canRepeat,
                onCheckedChange = { repeatsWeekly = it },
                lockIcon = !canRepeat,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Attendees · ${attendeeIds.size}/$maxAttendees",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.members.filter { it.status == com.kalendar.core.billing.MemberStatus.ACTIVE }
                    .take(8)
                    .chunked(2)
                    .forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { member ->
                                val selected = member.id in attendeeIds
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) Mint.copy(alpha = 0.16f) else SurfaceCard)
                                        .border(
                                            1.dp,
                                            if (selected) Mint else Outline,
                                            RoundedCornerShape(12.dp),
                                        )
                                        .clickable {
                                            attendeeIds = if (selected) {
                                                attendeeIds - member.id
                                            } else {
                                                (attendeeIds + member.id).take(maxAttendees)
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = member.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) TextPrimary else TextMuted,
                                            maxLines = 1,
                                        )
                                        if (selected) {
                                            Spacer(Modifier.weight(1f))
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = Mint,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
            }
            if (issues.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Amber.copy(alpha = 0.12f))
                        .padding(12.dp),
                ) {
                    issues.forEach { issue ->
                        Text(
                            text = "• ${issue.message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Amber,
                        )
                    }
                    if (issues.contains(ValidationIssue.RECURRENCE_NOT_ALLOWED)) {
                        Text(
                            text = "${Feature.RECURRING_EVENTS.displayName} is not in this plan — see the Plans tab.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            AccentButton(
                text = "Create event",
                onClick = {
                    issues = onCreate(
                        title,
                        calendarId,
                        startHour,
                        0,
                        duration,
                        allDay,
                        location,
                        repeatsWeekly && canRepeat,
                        attendeeIds,
                    )
                },
                icon = Icons.Rounded.Check,
            )
            Spacer(Modifier.height(26.dp))
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    lockIcon: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceCard)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                if (lockIcon) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ink,
                checkedTrackColor = Mint,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = SurfaceCard,
                uncheckedBorderColor = Outline,
            ),
        )
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Violet.copy(alpha = 0.22f) else SurfaceCard)
            .border(1.dp, if (selected) Violet else Outline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) TextPrimary else TextMuted,
        )
    }
}
