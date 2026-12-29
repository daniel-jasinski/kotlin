// WITH_STDLIB
@DslMarker
annotation class Tree

@Tree
abstract class Node(val name: String) {
    val children = ArrayList<Node>()
    var text = ""
    operator fun String.unaryPlus() { text += this }
    override fun toString(): String = "$name($text${children.joinToString("")})"
}

class Leaf : Node("leaf")
class Branch : Node("branch") {
    fun leaf(f: Leaf.() -> Unit) { children.add(Leaf().apply(f)) }
    fun branch(f: Branch.() -> Unit) { children.add(Branch().apply(f)) }
}

class Counter { var count = 0; fun next() = ++count }

fun box(): String {
    val counter = Counter()
    val tree = with(counter) {
        Branch().apply {
            +"a"
            leaf { +"b"; this@apply.text += next() }
            branch {
                leaf { text = "c" + next() }
                +"d"
            }
        }
    }
    return if (tree.toString() == "branch(a1leaf(b)branch(dleaf(c2)))") "OK" else tree.toString()
}
