package com.kalendar.data

import com.kalendar.core.billing.Member
import com.kalendar.core.calendar.model.CalendarBook
import com.kalendar.core.calendar.model.Event
import kotlinx.serialization.Serializable

@Serializable
data class AppSnapshot(
    val events: List<Event> = emptyList(),
    val calendars: List<CalendarBook> = emptyList(),
    val members: List<Member> = emptyList(),
    val workspaceName: String = "Northwind Collective",
    val domain: String = "northwind.example",
    val tierId: String = "team",
    val seats: Int = 12,
    val cycleName: String = "ANNUAL",
    val rootPromoClaimed: Boolean = false,
    val promoGrantedAtEpochSeconds: Long? = null,
    val promoExpiresAtEpochSeconds: Long? = null,
    val weekStartIsoDay: Int = 1,
    val selectedCalendarIds: List<String> = emptyList(),
) {
    val promoGrantStartedAt: Long? get() = promoGrantedAtEpochSeconds
}
