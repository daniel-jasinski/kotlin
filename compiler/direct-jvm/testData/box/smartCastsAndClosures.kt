// WITH_STDLIB
open class Node(val next: Node?)
class Named(val name: String, next: Node?) : Node(next)

fun later(f: () -> Unit) = f()

fun storedCondition(n: Node?): String {
    val named = n is Named
    val present = n?.next != null
    return (if (named) n.name else "?") + (if (present) n.next.next == null else "-")
}

fun assignedInPlace(all: List<Node>): String {
    var found: Node? = null
    all.forEach { if (it is Named) found = it }
    return if (found is Named) found.name else "none"
}

fun assignedLater(name: String): String {
    var found: Named? = null
    later { found = Named(name, null) }
    return if (found != null) found.name else "none"
}

fun changedAfter(n: Node): String {
    var k = n
    val out = StringBuilder()
    if (k is Named) listOf(1, 2).forEach { out.append(k.name).append(it) }
    k = Node(null)
    if (k is Named) out.append(k.name)
    return out.toString()
}

fun ownLoop(start: Node): String {
    fun walk(from: Node): String {
        val out = StringBuilder()
        var k: Node? = from
        while (k != null) {
            when (k) { is Named -> out.append(k.name) }
            k = k.next
        }
        return out.toString()
    }
    return walk(start)
}

fun box(): String {
    val c = Named("c", null)
    val chain = Named("a", Node(c))
    check(storedCondition(chain) == "afalse") { storedCondition(chain) }
    check(storedCondition(null) == "?-")
    check(assignedInPlace(listOf(chain, Node(null))) == "a")
    check(assignedLater("x") == "x")
    check(changedAfter(chain) == "a1a2")
    check(ownLoop(chain) == "ac")
    return "OK"
}
