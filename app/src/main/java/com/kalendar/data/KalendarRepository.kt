package com.kalendar.data

import com.kalendar.core.attestation.RootAccessProbe
import com.kalendar.core.attestation.RootEnvironment
import com.kalendar.core.attestation.RootReport
import com.kalendar.core.billing.BillingCycle
import com.kalendar.core.billing.Entitlements
import com.kalendar.core.billing.InviteResult
import com.kalendar.core.billing.Member
import com.kalendar.core.billing.MemberRole
import com.kalendar.core.billing.RootPromo
import com.kalendar.core.billing.SeatAccess
import com.kalendar.core.billing.Subscription
import com.kalendar.core.billing.SubscriptionStatus
import com.kalendar.core.billing.SubscriptionTier
import com.kalendar.core.billing.TierGrant
import com.kalendar.core.billing.Workspace
import com.kalendar.core.billing.withActiveGrants
import com.kalendar.core.calendar.engine.AgendaBuilder
import com.kalendar.core.calendar.engine.AgendaDay
import com.kalendar.core.calendar.engine.RecurrenceExpander
import com.kalendar.core.calendar.model.CalendarBook
import com.kalendar.core.calendar.model.Event
import com.kalendar.core.calendar.model.EventId
import com.kalendar.core.calendar.model.Occurrence
import com.kalendar.core.calendar.model.Weekday
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

class KalendarRepository(
    private val store: SnapshotStore,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val nowSeconds: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    private val _snapshot = MutableStateFlow(store.load())
    val snapshot: StateFlow<AppSnapshot> = _snapshot.asStateFlow()

    val zoneId: ZoneId get() = zone

    val calendars: List<CalendarBook> get() = _snapshot.value.calendars

    fun calendar(id: String): CalendarBook? = calendars.firstOrNull { it.id == id }

    fun now(): Long = nowSeconds()

    fun purchasedSubscription(): Subscription {
        val state = _snapshot.value
        val tier = SubscriptionTier.fromId(state.tierId) ?: SubscriptionTier.STARTER
        val cycle = runCatching { BillingCycle.valueOf(state.cycleName) }.getOrDefault(BillingCycle.ANNUAL)
        return Subscription(tier = tier, seats = state.seats, cycle = cycle, status = SubscriptionStatus.ACTIVE)
    }

    fun grants(nowEpochSeconds: Long = now()): List<TierGrant> {
        val state = _snapshot.value
        val grantedAt = state.promoGrantedAtEpochSeconds ?: return emptyList()
        val expiresAt = state.promoExpiresAtEpochSeconds ?: return emptyList()
        if (expiresAt <= grantedAt) return emptyList()
        return listOf(TierGrant(RootPromo.TIER, grantedAt, expiresAt))
    }

    fun effectiveSubscription(nowEpochSeconds: Long = now()): Subscription =
        purchasedSubscription().withActiveGrants(grants(nowEpochSeconds), nowEpochSeconds)

    fun entitlements(nowEpochSeconds: Long = now()): Entitlements =
        effectiveSubscription(nowEpochSeconds).entitlements()

    fun workspace(nowEpochSeconds: Long = now()): Workspace {
        val state = _snapshot.value
        return Workspace(
            id = "northwind",
            name = state.workspaceName,
            domain = state.domain,
            subscription = effectiveSubscription(nowEpochSeconds),
            members = state.members,
        )
    }

    fun occurrences(window: ClosedRange<LocalDate>): List<Occurrence> =
        RecurrenceExpander.expandAll(_snapshot.value.events, window)

    fun agenda(date: LocalDate): AgendaDay = AgendaBuilder.forDate(occurrences(date..date), date, zone)

    fun occurrencesByDate(window: ClosedRange<LocalDate>): Map<LocalDate, List<Occurrence>> =
        occurrences(window).groupBy { it.start.withZoneSameInstant(zone).toLocalDate() }

    fun addEvent(event: Event) = update { it.copy(events = it.events + event) }

    fun deleteEvent(id: EventId) = update { snapshot ->
        snapshot.copy(events = snapshot.events.filterNot { it.id == id })
    }

    fun setTier(tier: SubscriptionTier, seats: Int) = update { snapshot ->
        val maxSeats = tier.maxSeats ?: Int.MAX_VALUE
        snapshot.copy(tierId = tier.id, seats = seats.coerceIn(1, maxSeats))
    }

    fun setCycle(cycle: BillingCycle) = update { it.copy(cycleName = cycle.name) }

    fun claimRootPromo(grant: TierGrant) = update { snapshot ->
        snapshot.copy(
            rootPromoClaimed = true,
            promoGrantedAtEpochSeconds = grant.grantedAtEpochSeconds,
            promoExpiresAtEpochSeconds = grant.expiresAtEpochSeconds,
        )
    }

    fun setWeekStart(weekday: Weekday) = update { it.copy(weekStartIsoDay = weekday.isoDayNumber) }

    fun invite(member: Member): InviteResult {
        val current = workspace()
        return when (val result = current.invite(member)) {
            is InviteResult.Success -> {
                update { it.copy(members = result.workspace.members) }
                InviteResult.Success(workspace())
            }

            else -> result
        }
    }

    fun changeRole(memberId: String, role: MemberRole) = update { snapshot ->
        snapshot.copy(members = snapshot.members.map { if (it.id == memberId) it.copy(role = role) else it })
    }

    fun seatAccess(): SeatAccess = workspace().canInvite()

    private fun update(block: (AppSnapshot) -> AppSnapshot) {
        val next = block(_snapshot.value)
        _snapshot.value = next
        store.save(next)
    }
}

class RootPromoService(private val environment: RootEnvironment) {

    suspend fun checkRootAccess(): RootReport = withContext(Dispatchers.IO) {
        RootAccessProbe.probe(environment, executeSu = true, forceSuExecution = true)
    }
}
