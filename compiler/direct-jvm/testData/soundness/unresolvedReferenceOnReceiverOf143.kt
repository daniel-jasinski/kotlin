// K2: unresolved reference 'length' on receiver of type 'Nothing'.
val l = listOf(1)
inline fun <N, R : Any> Iterable<N>.mn(transform: (N) -> R?): List<R> = TODO()
fun m(x: String?) {}
fun f() {
val q = l.mn { null.also { println(1) } }
for (y in q) y.length
}
