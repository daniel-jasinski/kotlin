// K2: null cannot be a value of a non-null type 'Int'.
fun <V> q(m: MutableList<V>, x: () -> V): V = TODO()
fun f(m: java.util.ArrayList<Int>) = q(m) { null }
