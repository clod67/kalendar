package com.kalendar.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kalendar.AppContainer
import com.kalendar.core.billing.BillingCycle
import com.kalendar.core.billing.Entitlements
import com.kalendar.core.billing.Feature
import com.kalendar.core.billing.InviteResult
import com.kalendar.core.billing.Member
import com.kalendar.core.billing.MemberRole
import com.kalendar.core.billing.MemberStatus
import com.kalendar.core.billing.Money
import com.kalendar.core.billing.PlanCatalog
import com.kalendar.core.billing.PriceQuote
import com.kalendar.core.billing.RootPromo
import com.kalendar.core.billing.SeatAccess
import com.kalendar.core.billing.SeatSummary
import com.kalendar.core.billing.Subscription
import com.kalendar.core.billing.SubscriptionTier
import com.kalendar.core.billing.TierGrant
import com.kalendar.core.billing.Workspace
import com.kalendar.core.billing.withActiveGrants
import com.kalendar.core.calendar.engine.AgendaBuilder
import com.kalendar.core.calendar.engine.AgendaDay
import com.kalendar.core.calendar.engine.ConflictDetector
import com.kalendar.core.calendar.engine.EventDraft
import com.kalendar.core.calendar.engine.EventLimits
import com.kalendar.core.calendar.engine.EventValidator
import com.kalendar.core.calendar.engine.MonthGrid
import com.kalendar.core.calendar.engine.MonthGridFactory
import com.kalendar.core.calendar.engine.RecurrenceExpander
import com.kalendar.core.calendar.engine.ValidationIssue
import com.kalendar.core.calendar.model.Attendee
import com.kalendar.core.calendar.model.CalendarBook
import com.kalendar.core.calendar.model.Event
import com.kalendar.core.calendar.model.EventId
import com.kalendar.core.calendar.model.Frequency
import com.kalendar.core.calendar.model.Occurrence
import com.kalendar.core.calendar.model.RecurrenceRule
import com.kalendar.core.calendar.model.RsvpStatus
import com.kalendar.core.calendar.model.Weekday
import com.kalendar.data.KalendarRepository
import com.kalendar.data.RootPromoService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

class CalendarViewModel(
    private val repository: KalendarRepository,
    private val clock: () -> Long,
) : ViewModel() {

    private val zone = repository.zoneId
    private val today: LocalDate = LocalDate.now(zone)
    private val selectedDate = MutableStateFlow(today)
    private val month = MutableStateFlow(YearMonth.from(today))

    data class UiState(
        val grid: MonthGrid,
        val selectedDate: LocalDate,
        val today: LocalDate,
        val agenda: AgendaDay,
        val itemsByDate: Map<LocalDate, List<Occurrence>>,
        val calendars: Map<String, CalendarBook>,
        val entitlements: Entitlements,
        val busyMinutes: Int,
        val conflictCount: Int,
        val members: List<Member>,
        val promoExpiresAtEpochSeconds: Long?,
        val zoneId: java.time.ZoneId,
    )

    val state: StateFlow<UiState> = combine(
        repository.snapshot,
        selectedDate,
        month,
    ) { snapshot, selected, month ->
        val weekStart = Weekday.entries[(snapshot.weekStartIsoDay - 1).coerceIn(0, 6)]
        val grid = MonthGridFactory.of(month, weekStart, today)
        val window = grid.days.first().date..grid.days.last().date
        val occurrences = RecurrenceExpander.expandAll(snapshot.events, window)
        val itemsByDate = grid.days.associate { cell ->
            cell.date to occurrences
                .filter { it.overlapsDay(cell.date, zone) }
                .sortedBy { it.start.toInstant() }
        }
        val agenda = AgendaBuilder.forDate(occurrences, selected, zone)
        val nowEpochSeconds = clock()
        val promoExpiry = snapshot.promoExpiresAtEpochSeconds
            ?.takeIf { it > nowEpochSeconds && snapshot.rootPromoClaimed }
        UiState(
            grid = grid,
            selectedDate = selected,
            today = today,
            agenda = agenda,
            itemsByDate = itemsByDate,
            calendars = snapshot.calendars.associateBy { it.id },
            entitlements = repository.entitlements(clock()),
            busyMinutes = agenda.busyMinutes(zone),
            conflictCount = ConflictDetector.detect(agenda.items).size,
            members = snapshot.members,
            promoExpiresAtEpochSeconds = promoExpiry,
            zoneId = zone,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = initialState(),
    )

    private fun initialState(): UiState {
        val grid = MonthGridFactory.of(YearMonth.from(today), Weekday.MONDAY, today)
        return UiState(
            grid = grid,
            selectedDate = today,
            today = today,
            agenda = AgendaDay(today, emptyList()),
            itemsByDate = emptyMap(),
            calendars = emptyMap(),
            entitlements = repository.entitlements(clock()),
            busyMinutes = 0,
            conflictCount = 0,
            members = emptyList(),
            promoExpiresAtEpochSeconds = null,
            zoneId = zone,
        )
    }

    fun nextMonth() {
        month.value = month.value.plusMonths(1)
    }

    fun previousMonth() {
        month.value = month.value.minusMonths(1)
    }

    fun select(date: LocalDate) {
        selectedDate.value = date
        month.value = YearMonth.from(date)
    }

    fun goToToday() {
        selectedDate.value = today
        month.value = YearMonth.from(today)
    }

    fun createEvent(
        title: String,
        calendarId: String,
        startHour: Int,
        startMinute: Int,
        durationMinutes: Int,
        allDay: Boolean,
        location: String,
        repeatsWeekly: Boolean,
        attendeeIds: List<String>,
    ): List<ValidationIssue> {
        val date = selectedDate.value
        val start = if (allDay) {
            date.atStartOfDay(zone)
        } else {
            date.atTime(startHour, startMinute).atZone(zone)
        }
        val end = if (allDay) date.plusDays(1).atStartOfDay(zone) else start.plusMinutes(durationMinutes.toLong())
        val entitlements = repository.entitlements(clock())
        val limits = EventLimits(
            maxAttendees = entitlements.quotas.maxAttendeesPerEvent,
            maxDurationHours = 24,
            allowRecurrence = entitlements.canUseRecurrence(),
            maxReminders = entitlements.quotas.maxRemindersPerEvent,
        )
        val draft = EventDraft(
            title = title,
            calendarId = calendarId,
            start = start,
            end = end,
            allDay = allDay,
            location = location,
            attendeeCount = attendeeIds.size,
            hasRecurrence = repeatsWeekly,
            reminderMinutesBefore = listOf(10),
        )
        val issues = EventValidator.validate(draft, limits)
        if (issues.isNotEmpty()) return issues

        val members = repository.snapshot.value.members.associateBy { it.id }
        val event = Event(
            id = EventId("evt-${System.currentTimeMillis()}"),
            calendarId = calendarId,
            title = title.trim(),
            location = location.trim(),
            start = start,
            end = end,
            allDay = allDay,
            attendees = attendeeIds.mapNotNull { id ->
                members[id]?.let { member ->
                    Attendee(
                        memberId = member.id,
                        displayName = member.displayName,
                        email = member.email,
                        response = RsvpStatus.NEEDS_ACTION,
                        organizer = member.role == MemberRole.OWNER,
                    )
                }
            },
            recurrence = if (repeatsWeekly) {
                RecurrenceRule(frequency = Frequency.WEEKLY, count = 12)
            } else {
                null
            },
            reminderMinutesBefore = listOf(10),
            createdByMemberId = "u1",
        )
        repository.addEvent(event)
        select(date)
        return emptyList()
    }

    fun deleteEvent(id: EventId) = repository.deleteEvent(id)
}

data class PromoUiState(
    val checking: Boolean = false,
    val message: String? = null,
    val success: Boolean = false,
    val details: List<String> = emptyList(),
) {
    val hasFeedback: Boolean get() = message != null
}

class PlansViewModel(
    private val repository: KalendarRepository,
    private val promoService: RootPromoService,
    private val clock: () -> Long,
    private val promoEnabled: Boolean,
) : ViewModel() {

    private val cycle = MutableStateFlow(repository.purchasedSubscription().cycle)
    private val promo = MutableStateFlow(PromoUiState())
    private val ticker = flow {
        while (true) {
            emit(clock())
            delay(1_000)
        }
    }

    data class TierCard(
        val tier: SubscriptionTier,
        val quote: PriceQuote,
        val isCurrent: Boolean,
        val isDowngrade: Boolean,
        val highlights: List<String>,
        val extraFeatureCount: Int,
    )

    data class UiState(
        val purchased: Subscription,
        val effective: Subscription,
        val cycle: BillingCycle,
        val cards: List<TierCard>,
        val promoEnabled: Boolean,
        val promoClaimed: Boolean,
        val promoChecking: Boolean,
        val promoMessage: String?,
        val promoSuccess: Boolean,
        val promoDetails: List<String>,
        val activeGrant: TierGrant?,
        val grantLabel: String?,
        val featuresUnlocked: Int,
    )

    val state: StateFlow<UiState> = combine(
        repository.snapshot,
        cycle,
        promo,
        ticker,
    ) { _, selectedCycle, promoState, now ->
        val purchased = repository.purchasedSubscription()
        val effective = purchased.withActiveGrants(repository.grants(now), now)
        val activeGrant = repository.grants(now).firstOrNull { it.isActive(now) }
        val snapshot = repository.snapshot.value
        UiState(
            purchased = purchased,
            effective = effective,
            cycle = selectedCycle,
            cards = SubscriptionTier.entries.map { tier ->
                val previousFeatures = tier.previousTier?.features ?: emptySet()
                val highlights = (tier.features - previousFeatures)
                    .sortedBy { it.ordinal }
                    .take(3)
                    .map { it.displayName }
                val rest = (tier.features - previousFeatures).size - highlights.size
                TierCard(
                    tier = tier,
                    quote = PlanCatalog.quote(tier, selectedCycle, snapshot.seats),
                    isCurrent = purchased.tier == tier,
                    isDowngrade = purchased.tier.rank > tier.rank,
                    highlights = highlights.ifEmpty {
                        tier.features.sortedBy { it.ordinal }.take(3).map { it.displayName }
                    },
                    extraFeatureCount = rest.coerceAtLeast(0),
                )
            },
            promoEnabled = promoEnabled,
            promoClaimed = snapshot.rootPromoClaimed,
            promoChecking = promoState.checking,
            promoMessage = promoState.message,
            promoSuccess = promoState.success,
            promoDetails = promoState.details,
            activeGrant = activeGrant,
            grantLabel = activeGrant?.remainingLabel(now),
            featuresUnlocked = effective.tier.features.count { !purchased.tier.includes(it) },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = fallbackState(),
    )

    private fun fallbackState(): UiState {
        val purchased = repository.purchasedSubscription()
        return UiState(
            purchased = purchased,
            effective = purchased,
            cycle = purchased.cycle,
            cards = emptyList(),
            promoEnabled = promoEnabled,
            promoClaimed = false,
            promoChecking = false,
            promoMessage = null,
            promoSuccess = false,
            promoDetails = emptyList(),
            activeGrant = null,
            grantLabel = null,
            featuresUnlocked = 0,
        )
    }

    fun setCycle(newCycle: BillingCycle) {
        cycle.value = newCycle
        repository.setCycle(newCycle)
    }

    fun checkRootPromo() {
        if (!promoEnabled) return
        if (promo.value.checking) return
        if (repository.snapshot.value.rootPromoClaimed) return
        promo.update { it.copy(checking = true, message = null, details = emptyList()) }
        viewModelScope.launch {
            val report = runCatching { promoService.checkRootAccess() }.getOrNull()
            if (report?.hasRootAccess == true) {
                repository.claimRootPromo(RootPromo.grant(clock()))
                promo.update {
                    it.copy(
                        checking = false,
                        success = true,
                        message = "Root access granted — Pro is active for 60 seconds.",
                        details = report.details,
                    )
                }
            } else {
                promo.update {
                    it.copy(
                        checking = false,
                        success = false,
                        message = "No root access granted. Pro stays locked until the check passes.",
                        details = report?.details.orEmpty(),
                    )
                }
            }
        }
    }

    fun dismissPromoFeedback() {
        promo.update { it.copy(message = null, details = emptyList()) }
    }

    fun upgradeTo(tier: SubscriptionTier) {
        val seats = repository.snapshot.value.members.count { it.status == MemberStatus.ACTIVE }
            .coerceAtLeast(1)
        repository.setTier(tier, seats.coerceAtLeast(repository.purchasedSubscription().seats))
    }

    fun priceFor(tier: SubscriptionTier): Money =
        PlanCatalog.quote(tier, repository.purchasedSubscription().cycle, repository.snapshot.value.seats).totalPerCycle
}

class TeamViewModel(
    private val repository: KalendarRepository,
    private val clock: () -> Long,
) : ViewModel() {

    private val message = MutableStateFlow<String?>(null)

    data class UiState(
        val workspace: Workspace,
        val seats: SeatSummary,
        val entitlements: Entitlements,
        val message: String?,
        val pendingInvites: Int,
    )

    val state: StateFlow<UiState> = combine(repository.snapshot, message) { _, note ->
        val workspace = repository.workspace(clock())
        UiState(
            workspace = workspace,
            seats = workspace.seats,
            entitlements = workspace.entitlements,
            message = note,
            pendingInvites = workspace.pendingInvites.size,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState(
            workspace = repository.workspace(clock()),
            seats = repository.workspace(clock()).seats,
            entitlements = repository.entitlements(clock()),
            message = null,
            pendingInvites = 0,
        ),
    )

    fun invite(displayName: String, email: String, role: MemberRole) {
        if (displayName.isBlank() || email.isBlank()) {
            message.value = "Name and email are required"
            return
        }
        val member = Member(
            id = "u-${System.currentTimeMillis()}",
            displayName = displayName.trim(),
            email = email.trim(),
            role = role,
            status = MemberStatus.INVITED,
        )
        message.value = when (val result = repository.invite(member)) {
            is InviteResult.Success -> "Invite sent to ${member.email}"
            is InviteResult.DuplicateEmail -> "${member.email} is already in the workspace"
            is InviteResult.SeatLimit -> "Seat limit reached for ${result.access.tier.displayName} (${result.access.maxSeats} seats). Upgrade to invite more people."
        }
    }

    fun changeRole(memberId: String, role: MemberRole) {
        repository.changeRole(memberId, role)
    }

    fun clearMessage() {
        message.value = null
    }

    fun seatAccess(): SeatAccess = repository.seatAccess()

    fun featureUnlocked(feature: Feature): Boolean = repository.entitlements(clock()).includes(feature)
}

class AppViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val viewModel: ViewModel = when {
            modelClass.isAssignableFrom(CalendarViewModel::class.java) ->
                CalendarViewModel(container.repository, container.clock)

            modelClass.isAssignableFrom(PlansViewModel::class.java) ->
                PlansViewModel(container.repository, container.rootPromoService, container.clock, container.promoEnabled)

            modelClass.isAssignableFrom(TeamViewModel::class.java) ->
                TeamViewModel(container.repository, container.clock)

            else -> error("Unknown view model: ${modelClass.name}")
        }
        return viewModel as T
    }
}
