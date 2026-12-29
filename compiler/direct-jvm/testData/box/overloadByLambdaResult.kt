// WITH_STDLIB
// FULL_JDK

// The result of a lambda decides between overloads.
class Item(val name: String, val count: Int)

class Counter { var hits = 0; var last: Counter? = null }

private fun returnsEarly(l: List<String>): Int { return l.sumOf { if (it.isEmpty()) return -1; it.length } }

private var evaluated = 0
private fun next(): Int { evaluated++; return evaluated }

fun box(): String {
    val l = listOf("a", "bcd", "", "ef")
    val sums = listOf<Any>(l.sumOf { it.length }, l.sumOf { it.length.toLong() }, l.sumOf { 1.5 }, l.sumOf { 1 }, l.sumOf { if (it.isEmpty()) 1 else it.length.toLong() })
    if (sums != listOf<Any>(6, 6L, 6.0, 4, 7L)) return "sums: $sums"
    if (l.flatMap { it.asSequence() } != l.flatMap { it.toList() }) return "flatMap"
    if (l.map { it.replaceFirstChar { c -> c.uppercase() } } != listOf("A", "Bcd", "", "Ef")) return "replaceFirstChar"
    if (returnsEarly(l) != -1 || returnsEarly(listOf("x")) != 1) return "return from the lambda"
    var seen = ""
    if (listOf(Item("x", 1), Item("y", 2)).sumOf { seen += it.name; it.count } != 3 || seen != "xy") return "the lambda runs once per element: $seen"

    // An open call as an argument of an overloaded function.
    val text = StringBuilder().append(l.maxOf { it.length }).append(l.run { size }).append(l.minOf { it }).toString()
    if (text != "34") return "append: $text"

    // A safe assignment evaluates the value only when there is a receiver.
    var c: Counter? = null
    c?.hits = next()
    c?.hits += next()
    if (evaluated != 0 || c?.hits++ != null) return "assignment through null"
    c = Counter()
    c?.hits = next()
    c?.hits += next()
    if (c?.hits++ != 3 || c.hits != 4) return "safe assignment: ${c?.hits}"
    c?.last?.hits = next()
    c?.last = c
    c?.last?.hits = 9
    if (evaluated != 2 || c?.hits != 9) return "safe chain"

    // Overrides of the collections in Java have the types that Kotlin knows.
    val m = HashMap<String, Int>()
    for (s in l + l) m.merge(s, 1, Int::plus)
    m.merge("a", 5) { a, b -> a * b }
    if (m["a"] != 10 || m["ef"] != 2) return "merge: $m"
    if (m.computeIfPresent("none") { _, v -> v + 1 } != null) return "computeIfPresent"
    if (java.util.Vector(l).elements().let { e -> var n = 0; for (s in e) n += s.length; n } != 6) return "enumeration"
    return "OK"
}
