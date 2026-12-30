// K2: unresolved reference 'length' on receiver of type 'Nothing'.
val l = listOf(1)
inline fun <N, R : Any> Iterable<N>.mn(transform: (N) -> R?): List<R> = TODO()
fun m(x: String?) {}
fun f() {
val q = l.mn { if (it == 1) null else null }
for (y in q) y.length
}
