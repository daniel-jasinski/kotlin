package layers

@JvmInline
value class Cents(val count: Long)

data class Amount(val cents: Cents, val currency: Currency = Currency.EUR) : Comparable<Amount> {
    val isNegative: Boolean get() = cents.count < 0

    operator fun plus(other: Amount): Amount = Amount(Cents(cents.count + other.cents.count), currency)
    operator fun times(factor: Int): Amount = copy(cents = Cents(cents.count * factor))
    operator fun unaryMinus() = Amount(Cents(-cents.count), currency)
    override fun compareTo(other: Amount): Int = cents.count.compareTo(other.cents.count)

    companion object {
        const val SCALE = 100
        val ZERO = Amount(Cents(0))
        operator fun invoke(units: Int) = Amount(Cents(units.toLong() * SCALE))
    }
}

enum class Currency(val sign: String) { EUR("e"), USD("$"), PLN("zl") }
