// WITH_STDLIB
// After one of several type checks a value has the type that they share.
sealed interface Node
sealed interface Named : Node { val name: String }
class Leaf(override val name: String) : Named
class Branch(override val name: String, val parts: Int) : Named
class Gap : Node

fun Node.named(): Named? = when (this) { is Leaf, is Branch -> this; is Gap -> null }
fun name(n: Node) = if (n is Leaf || n is Branch) n.name else "gap"
fun size(x: Any): Int {
    if (x !is List<*> && x !is Set<*>) return -1
    return x.size
}
fun length(x: Any?): Int {
    while (true) {
        if (x is String) break
        if (x is StringBuilder) break
        return 0
    }
    return x.length
}
fun assigned(b: Boolean): Int {
    var x: Any = 1
    if (b) x = "abc" else x = StringBuilder("ab")
    return x.length
}

fun kind(x: Any) = "any"
fun kind(x: Comparable<*>) = "comparable"
fun choose(x: Any) = when (x) { is Int, is String -> kind(x); else -> kind(x) }

fun box(): String {
    val results = "${Leaf("a").named()?.name} ${Gap().named()} ${name(Branch("b", 1))} ${name(Gap())} ${size(listOf(1))} ${size(setOf(1, 2))} ${size("x")} " +
        "${length("abc")} ${length(StringBuilder("ab"))} ${length(null)} ${assigned(true)} ${assigned(false)} ${choose(1)} ${choose('c')}"
    return if (results == "a null b gap 1 2 -1 3 2 0 3 2 comparable any") "OK" else results
}
