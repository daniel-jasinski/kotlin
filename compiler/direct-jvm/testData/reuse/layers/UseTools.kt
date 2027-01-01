package layers.use

import layers.*

private val title by Named("title")
private val short: Check<String> = { it.length < 5 }

fun loop(range: Range): Int { var sum = 0; for (i in range) if (i in range) sum += i; return sum }
fun shown(list: List<Any>): List<Int> = traced("shown") { list.only<Int> { it > 1 } }
fun rule(): Rule<String> = all({ it.isNotEmpty() }, Rule { short(it) }, { it != title })
fun page() = build { part("a"); group("b") { part("c") } }

@OptIn(Unstable::class)
fun count(): Int = unstable() + page().length
fun words(): String = describe(1) + describe(Amount(1)) + describe(Price.ZERO)
