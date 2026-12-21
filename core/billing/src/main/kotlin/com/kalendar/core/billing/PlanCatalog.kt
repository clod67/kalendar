package com.kalendar.core.billing

data class PriceQuote(
    val tier: SubscriptionTier,
    val cycle: BillingCycle,
    val seats: Int,
    val perSeatPerMonth: Money,
    val effectivePerSeatPerMonth: Money,
    val totalPerCycle: Money,
    val totalPerYear: Money,
    val annualSavings: Money,
)

data class ProrationQuote(
    val creditForUnusedTime: Money,
    val chargeForNewPlan: Money,
    val dueNow: Money,
    val isCredit: Boolean,
    val daysRemaining: Int,
    val daysInCycle: Int,
)

object PlanCatalog {

    fun all(): List<SubscriptionTier> = SubscriptionTier.entries.toList()

    fun priced(): List<SubscriptionTier> = all().filterNot { it.isFree }

    fun quote(tier: SubscriptionTier, cycle: BillingCycle, seats: Int): PriceQuote {
        val seatCount = seats.coerceIn(1, tier.maxSeats ?: Int.MAX_VALUE)
        val perSeat = tier.monthlyPricePerSeat
        val totalPerCycle = when (cycle) {
            BillingCycle.MONTHLY -> perSeat * seatCount
            BillingCycle.ANNUAL -> perSeat * seatCount * cycle.billedMonths
        }
        val monthsBilled = if (cycle == BillingCycle.ANNUAL) 12 else 1
        val effectivePerSeatPerMonth = if (seatCount == 0) Money.ZERO_USD else totalPerCycle.divide(seatCount * monthsBilled)
        val totalPerYear = if (cycle == BillingCycle.ANNUAL) totalPerCycle else perSeat * seatCount * 12
        val listPerYear = perSeat * seatCount * 12
        return PriceQuote(
            tier = tier,
            cycle = cycle,
            seats = seatCount,
            perSeatPerMonth = perSeat,
            effectivePerSeatPerMonth = effectivePerSeatPerMonth,
            totalPerCycle = totalPerCycle,
            totalPerYear = totalPerYear,
            annualSavings = (listPerYear - totalPerYear).let { if (it.minorUnits < 0) Money.ZERO_USD else it },
        )
    }

    fun annualDiscountPercent(): Int =
        (100 * BillingCycle.ANNUAL.freeMonths) / BillingCycle.ANNUAL.months

    fun proration(
        current: Subscription,
        targetTier: SubscriptionTier,
        daysRemaining: Int,
        daysInCycle: Int = 365,
        seats: Int = current.seats,
    ): ProrationQuote {
        require(daysInCycle > 0) { "Cycle must have at least one day" }
        val days = daysRemaining.coerceIn(0, daysInCycle)
        val credit = current.costPerCycle().scaled(days.toLong(), daysInCycle.toLong())
        val target = Subscription(
            tier = targetTier,
            seats = seats.coerceIn(1, targetTier.maxSeats ?: Int.MAX_VALUE),
            cycle = current.cycle,
        )
        val charge = target.costPerCycle().scaled(days.toLong(), daysInCycle.toLong())
        val dueNow = charge - credit
        return ProrationQuote(
            creditForUnusedTime = credit,
            chargeForNewPlan = charge,
            dueNow = dueNow.absolute,
            isCredit = dueNow.isCredited,
            daysRemaining = days,
            daysInCycle = daysInCycle,
        )
    }

    fun recommendedTier(activeSeats: Int, needsSso: Boolean, needsApi: Boolean): SubscriptionTier {
        val baseline = when {
            needsSso -> SubscriptionTier.ENTERPRISE
            needsApi -> SubscriptionTier.TEAM
            activeSeats > 10 -> SubscriptionTier.PRO
            activeSeats > 3 -> SubscriptionTier.PLUS
            else -> SubscriptionTier.STARTER
        }
        return all()
            .filter { it.rank >= baseline.rank && (it.maxSeats == null || it.maxSeats >= activeSeats) }
            .minByOrNull { it.rank }
            ?: SubscriptionTier.ENTERPRISE_PLUS
    }

    fun featureMatrix(): List<FeatureMatrixRow> =
        Feature.entries.map { feature ->
            FeatureMatrixRow(
                feature = feature,
                includedIn = all().filter { it.includes(feature) },
                minimumTier = SubscriptionTier.cheapestIncluding(feature),
            )
        }
}

data class FeatureMatrixRow(
    val feature: Feature,
    val includedIn: List<SubscriptionTier>,
    val minimumTier: SubscriptionTier,
)
