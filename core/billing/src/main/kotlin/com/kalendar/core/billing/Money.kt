package com.kalendar.core.billing

data class Money(val minorUnits: Long, val currency: String = "USD") : Comparable<Money> {

    operator fun plus(other: Money): Money {
        requireCurrency(other)
        return copy(minorUnits = minorUnits + other.minorUnits)
    }

    operator fun minus(other: Money): Money {
        requireCurrency(other)
        return copy(minorUnits = minorUnits - other.minorUnits)
    }

    operator fun times(factor: Int): Money = copy(minorUnits = minorUnits * factor)

    fun percentage(percent: Int): Money = copy(minorUnits = minorUnits * percent / 100)

    fun divide(factor: Int): Money {
        require(factor != 0) { "Cannot divide by zero" }
        return copy(minorUnits = minorUnits / factor)
    }

    fun scaled(numerator: Long, denominator: Long): Money {
        require(denominator != 0L) { "Cannot divide by zero" }
        return copy(minorUnits = minorUnits * numerator / denominator)
    }

    val isZero: Boolean get() = minorUnits == 0L

    val isCredited: Boolean get() = minorUnits < 0

    val absolute: Money get() = copy(minorUnits = kotlin.math.abs(minorUnits))

    fun formatted(): String {
        val prefix = if (currency == "USD") "$" else "$currency "
        val sign = if (minorUnits < 0) "-" else ""
        val value = kotlin.math.abs(minorUnits)
        val whole = value / 100
        val cents = (value % 100).toString().padStart(2, '0')
        return "$sign$prefix$whole.$cents"
    }

    private fun requireCurrency(other: Money) {
        require(currency == other.currency) { "Currency mismatch: $currency vs ${other.currency}" }
    }

    override fun compareTo(other: Money): Int {
        requireCurrency(other)
        return minorUnits.compareTo(other.minorUnits)
    }

    companion object {
        val ZERO_USD: Money = Money(0)
    }
}

enum class BillingCycle(val months: Int, val freeMonths: Int, val displayName: String) {
    MONTHLY(months = 1, freeMonths = 0, displayName = "Monthly"),
    ANNUAL(months = 12, freeMonths = 2, displayName = "Annual"),
    ;

    val billedMonths: Int get() = months - freeMonths
}
