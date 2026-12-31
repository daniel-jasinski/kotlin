// K2: unresolved reference 'length' on receiver of type 'Comparable<*> & Serializable'.
class M<I>(val v: I)
fun <T> w(g: (T) -> Unit, h: MutableList<T>.() -> Unit): T = TODO()
fun f() = w({ it.length }, { add(""); add(1) })
