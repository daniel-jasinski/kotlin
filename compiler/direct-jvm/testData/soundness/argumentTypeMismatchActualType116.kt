// K2: argument type mismatch: actual type is 'Any', but 'String?' was expected.
val l = listOf(1)
inline fun <N, R : Any> Iterable<N>.mn(transform: (N) -> R?): List<R> = TODO()
fun m(x: String?) {}
fun f() {
val q = l.mn { when { it == 1 -> null; else -> null.also { println(1) } } }
for (x in q) m(x)
}
