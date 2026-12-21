package com.kalendar.ui.calendar

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kalendar.core.calendar.engine.DayCell
import com.kalendar.core.calendar.engine.MonthGridFactory
import com.kalendar.core.calendar.model.EventId
import com.kalendar.core.calendar.model.Occurrence
import com.kalendar.ui.CalendarViewModel
import com.kalendar.ui.components.GhostButton
import com.kalendar.ui.components.ScreenBackground
import com.kalendar.ui.components.TierPill
import com.kalendar.ui.theme.Amber
import com.kalendar.ui.theme.Ink
import com.kalendar.ui.theme.Mint
import com.kalendar.ui.theme.SurfaceCard
import com.kalendar.ui.theme.TextMuted
import com.kalendar.ui.theme.TextPrimary
import com.kalendar.ui.theme.TextSecondary
import com.kalendar.ui.theme.Violet
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun CalendarScreen(
    state: CalendarViewModel.UiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onCreateEvent: (
        title: String,
        calendarId: String,
        startHour: Int,
        startMinute: Int,
        durationMinutes: Int,
        allDay: Boolean,
        location: String,
        repeatsWeekly: Boolean,
        attendeeIds: List<String>,
    ) -> List<com.kalendar.core.calendar.engine.ValidationIssue>,
    onDeleteEvent: (EventId) -> Unit,
) {
    var showEditor by remember { mutableStateOf(false) }
    var nowSeconds by remember { mutableStateOf(System.currentTimeMillis() / 1000) }
    val promoExpiry = state.promoExpiresAtEpochSeconds
    LaunchedEffect(promoExpiry) {
        while (true) {
            nowSeconds = System.currentTimeMillis() / 1000
            if (promoExpiry == null || nowSeconds >= promoExpiry) break
            kotlinx.coroutines.delay(1_000)
        }
    }
    val promoLabel = promoExpiry
        ?.takeIf { it > nowSeconds }
        ?.let { remaining ->
            val seconds = remaining - nowSeconds
            "%d:%02d".format(seconds / 60, seconds % 60)
        }

    ScreenBackground {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.grid.month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                            .replaceFirstChar(Char::uppercase),
                        style = MaterialTheme.typography.displaySmall,
                        color = TextPrimary,
                    )
                    Text(
                        text = "${state.grid.month.year} · ${state.agenda.items.size} events on ${state.selectedDate.dayOfMonth}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
                TierPill(tier = state.entitlements.tier, promoLabel = promoLabel)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPreviousMonth) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous month",
                        tint = TextSecondary,
                    )
                }
                GhostButton(text = "Today", onClick = onToday, icon = Icons.Rounded.Today)
                Spacer(Modifier.width(8.dp))
                if (state.conflictCount > 0) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Amber.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.EventBusy,
                            contentDescription = null,
                            tint = Amber,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${state.conflictCount} conflicts",
                            style = MaterialTheme.typography.labelSmall,
                            color = Amber,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onNextMonth) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Next month",
                        tint = TextSecondary,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            WeekHeader(weekStart = state.grid.weekStart)
            Spacer(Modifier.height(4.dp))
            MonthGridBlock(
                state = state,
                onSelectDate = onSelectDate,
            )
            Spacer(Modifier.height(12.dp))
            SelectedDayHeader(state = state)
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.agenda.items.isEmpty()) {
                    item {
                        Text(
                            text = "Nothing scheduled. Tap + to block time.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }
                items(state.agenda.items, key = { it.event.id.value + it.start.toInstant() }) { occurrence ->
                    AgendaRow(
                        occurrence = occurrence,
                        color = state.calendars[occurrence.event.calendarId]?.colorArgb?.let { Color(it) } ?: Violet,
                        zone = state.zoneId,
                        onDelete = { onDeleteEvent(occurrence.event.id) },
                    )
                }
                item { Spacer(Modifier.height(96.dp)) }
            }
        }
        Box(modifier = Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.BottomEnd) {
            ExtendedFloatingActionButton(
                onClick = { showEditor = true },
                containerColor = Violet,
                contentColor = Ink,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("New event", fontWeight = FontWeight.SemiBold) },
            )
        }
    }

    if (showEditor) {
        EventEditorSheet(
            state = state,
            onDismiss = { showEditor = false },
            onCreate = { title, calendarId, hour, minute, duration, allDay, location, repeats, attendees ->
                val issues = onCreateEvent(
                    title,
                    calendarId,
                    hour,
                    minute,
                    duration,
                    allDay,
                    location,
                    repeats,
                    attendees,
                )
                if (issues.isEmpty()) {
                    showEditor = false
                }
                issues
            },
        )
    }
}

@Composable
private fun WeekHeader(weekStart: com.kalendar.core.calendar.model.Weekday) {
    Row(modifier = Modifier.fillMaxWidth()) {
        MonthGridFactory.weekdayLabels(weekStart).forEach { label ->
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun MonthGridBlock(
    state: CalendarViewModel.UiState,
    onSelectDate: (LocalDate) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        state.grid.weeks.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { cell ->
                    DayCellView(
                        cell = cell,
                        selected = cell.date == state.selectedDate,
                        items = state.itemsByDate[cell.date].orEmpty(),
                        calendars = state.calendars,
                        onSelect = onSelectDate,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayCellView(
    cell: DayCell,
    selected: Boolean,
    items: List<Occurrence>,
    calendars: Map<String, com.kalendar.core.calendar.model.CalendarBook>,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val background by animateColorAsState(
        targetValue = when {
            selected -> Violet.copy(alpha = 0.20f)
            cell.isToday -> Mint.copy(alpha = 0.10f)
            else -> Color.Transparent
        },
        label = "cellBackground",
    )
    val border = when {
        selected -> Violet
        cell.isToday -> Mint.copy(alpha = 0.6f)
        else -> Color.Transparent
    }
    Box(
        modifier = modifier
            .height(50.dp)
            .padding(2.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable { onSelect(cell.date) },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = cell.date.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (cell.isToday || selected) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    selected -> TextPrimary
                    cell.inMonth -> TextPrimary
                    else -> TextMuted.copy(alpha = 0.55f)
                },
            )
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                items.take(3).forEach { occurrence ->
                    val color = calendars[occurrence.event.calendarId]?.colorArgb?.let { Color(it) } ?: Violet
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (cell.inMonth) color else color.copy(alpha = 0.4f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedDayHeader(state: CalendarViewModel.UiState) {
    val date = state.selectedDate
    val weekday = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH).replaceFirstChar(Char::uppercase)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "$weekday, ${date.dayOfMonth} ${date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Text(
                text = if (state.busyMinutes == 0) {
                    "Free day"
                } else {
                    "Booked ${state.busyMinutes / 60}h ${state.busyMinutes % 60}m"
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
        }
    }
}

@Composable
private fun AgendaRow(
    occurrence: Occurrence,
    color: Color,
    zone: java.time.ZoneId,
    onDelete: () -> Unit,
) {
    val start = occurrence.start.withZoneSameInstant(zone)
    val end = occurrence.end.withZoneSameInstant(zone)
    val time = if (occurrence.isAllDay) "All day" else "%02d:%02d – %02d:%02d".format(
        start.hour,
        start.minute,
        end.hour,
        end.minute,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceCard.copy(alpha = 0.9f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(44.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = occurrence.event.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = time, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (occurrence.event.location.isNotBlank()) {
                    Icon(
                        Icons.Rounded.Place,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = occurrence.event.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(10.dp))
                }
                if (occurrence.event.attendees.isNotEmpty()) {
                    Icon(
                        Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = occurrence.event.attendees.size.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                    Spacer(Modifier.width(10.dp))
                }
                if (occurrence.recurring) {
                    Icon(
                        Icons.Rounded.Repeat,
                        contentDescription = "Recurring",
                        tint = TextMuted,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        GhostButton(text = "Delete", onClick = onDelete)
    }
}
