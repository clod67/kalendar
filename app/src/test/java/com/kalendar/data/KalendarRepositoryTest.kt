package com.kalendar.data

import com.kalendar.core.billing.InviteResult
import com.kalendar.core.billing.Member
import com.kalendar.core.billing.MemberRole
import com.kalendar.core.billing.MemberStatus
import com.kalendar.core.billing.RootPromo
import com.kalendar.core.billing.SubscriptionTier
import com.kalendar.core.calendar.engine.RecurrenceExpander
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate
import java.time.ZoneId

class KalendarRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private var now = 1_700_000_000L

    private fun repository(): KalendarRepository {
        val file = folder.newFile("state.json")
        file.writeText("")
        return KalendarRepository(
            store = SnapshotStore(file) { SeedData.snapshot(LocalDate.of(2025, 3, 3), ZoneId.of("Europe/Berlin")) },
            zone = ZoneId.of("Europe/Berlin"),
            nowSeconds = { now },
        )
    }

    @Test
    fun `seed snapshot carries calendars, members and events`() {
        val repository = repository()
        val snapshot = repository.snapshot.value
        assertEquals(4, snapshot.calendars.size)
        assertEquals(8, snapshot.members.size)
        assertTrue(snapshot.events.size >= 8)
        assertEquals(SubscriptionTier.PLUS, repository.purchasedSubscription().tier)
    }

    @Test
    fun `occurrences expand across the seeded month`() {
        val repository = repository()
        val occurrences = repository.occurrences(LocalDate.of(2025, 3, 1)..LocalDate.of(2025, 3, 31))
        assertTrue(occurrences.size > 20)
        assertTrue(occurrences.any { it.event.title == "Engineering standup" })
        assertTrue(occurrences.any { it.isAllDay })
    }

    @Test
    fun `root promo grants pro for one minute then reverts`() {
        val repository = repository()
        assertEquals(SubscriptionTier.PLUS, repository.effectiveSubscription(now).tier)

        repository.claimRootPromo(RootPromo.grant(now))
        assertEquals(SubscriptionTier.PRO, repository.effectiveSubscription(now).tier)
        assertEquals(SubscriptionTier.PRO, repository.effectiveSubscription(now + 59).tier)
        assertTrue(repository.snapshot.value.rootPromoClaimed)
        assertEquals(SubscriptionTier.PLUS, repository.effectiveSubscription(now + 60).tier)

        val persistedGrant = repository.grants(now).single()
        assertEquals(60, persistedGrant.durationSeconds)
    }

    @Test
    fun `purchased plan is untouched by the promo`() {
        val repository = repository()
        repository.claimRootPromo(RootPromo.grant(now))
        assertEquals(SubscriptionTier.PLUS, repository.purchasedSubscription().tier)
        assertEquals(SubscriptionTier.PRO, repository.effectiveSubscription(now).tier)
        assertEquals(8, repository.purchasedSubscription().seats)
    }

    @Test
    fun `tier change clamps seats to the plan ceiling`() {
        val repository = repository()
        repository.setTier(SubscriptionTier.STARTER, seats = 40)
        assertEquals(SubscriptionTier.STARTER, repository.purchasedSubscription().tier)
        assertEquals(3, repository.purchasedSubscription().seats)
    }

    @Test
    fun `invite respects the seat ceiling of the plan`() {
        val repository = repository()
        repository.setTier(SubscriptionTier.STARTER, seats = 3)
        repository.changeRole("u1", MemberRole.OWNER)
        val result = repository.invite(
            Member(
                id = "new",
                displayName = "New Person",
                email = "new@northwind.example",
                status = MemberStatus.INVITED,
            ),
        )
        assertTrue(result is InviteResult.SeatLimit)
        assertEquals(3, (result as InviteResult.SeatLimit).access.maxSeats)
    }

    @Test
    fun `state survives a store round trip`() {
        val file = folder.newFile("round-trip.json")
        val store = SnapshotStore(file) { SeedData.snapshot(LocalDate.of(2025, 3, 3), ZoneId.of("Europe/Berlin")) }
        val repository = KalendarRepository(store, ZoneId.of("Europe/Berlin"), nowSeconds = { now })
        repository.claimRootPromo(RootPromo.grant(now))
        repository.setTier(SubscriptionTier.ENTERPRISE, 25)

        val reloaded = KalendarRepository(SnapshotStore(file) { SeedData.snapshot() }, ZoneId.of("Europe/Berlin")) { now }
        assertEquals(SubscriptionTier.ENTERPRISE, reloaded.purchasedSubscription().tier)
        assertEquals(25, reloaded.purchasedSubscription().seats)
        assertTrue(reloaded.snapshot.value.rootPromoClaimed)
        assertNotNull(reloaded.grants(now).firstOrNull())
    }

    @Test
    fun `deleting an event removes it from the expansion`() {
        val repository = repository()
        val event = repository.snapshot.value.events.first()
        repository.deleteEvent(event.id)
        val occurrences = repository.occurrences(LocalDate.of(2025, 3, 1)..LocalDate.of(2025, 3, 31))
        assertFalse(occurrences.any { it.event.id == event.id })
    }

    @Test
    fun `calendar lookups resolve colours`() {
        val repository = repository()
        assertNotNull(repository.calendar("eng"))
        assertEquals("Engineering", repository.calendar("eng")?.name)
    }

    @Test
    fun `agenda for a seeded day is not empty`() {
        val repository = repository()
        val agenda = repository.agenda(LocalDate.of(2025, 3, 3))
        assertTrue(agenda.items.isNotEmpty())
        assertTrue(RecurrenceExpander.expandAll(repository.snapshot.value.events, LocalDate.of(2025, 3, 3)..LocalDate.of(2025, 3, 3)).isNotEmpty())
    }
}
