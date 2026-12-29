// K2: cannot infer type for type parameter 'K'. Specify it explicitly.
class D<K : Any> { fun parse(p: K) {}
 fun get(): K = null!! }
fun <K : Any> def(d: D<out K>.() -> Unit) {}
fun main() { def { val x = get() } }
