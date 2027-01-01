package layers.use

import layers.Amount
import layers.Currency
import layers.Registry

fun total(all: List<Amount>): Amount = all.fold(Amount.ZERO) { a, b -> a + b }
fun double(name: String) = Registry.find(name)?.let { it * 2 }
fun parts(amount: Amount): String { val (cents, currency) = amount; return "${cents.count} $currency" }
fun sign(currency: Currency): Int = when (currency) { Currency.EUR -> 1; Currency.USD -> 2; Currency.PLN -> 3 }
fun smaller(a: Amount, b: Amount) = if (a < b) a else -b
