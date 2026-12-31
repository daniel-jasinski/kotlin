package forms.pq1
class F(val message: String, var n: Int, val o: Int?)
fun interface K<T, R> { fun map(t: T): R }
fun a(f: F) = K<F, Any?>(F::o).map(f) != null
