package forms.pq4
fun interface I<T> { fun map(t: T): Int }
class F(val message: String, var n: Int, val o: Int?)
fun a(f: F) = I(F::n).map(f) != 5
fun b(f: F) { val n = I(F::n); f.n = 5; n.map(f) }
