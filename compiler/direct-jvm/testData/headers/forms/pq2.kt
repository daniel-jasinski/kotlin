package forms.pq2
class F(val message: String, var n: Int, val o: Int?)
val F.ext get() = message.length
fun interface K<T, R> { fun map(t: T): R }
fun <T, R> use(k: K<T, R>, t: T) = k.map(t)
fun a(f: F) = use(F::message, f) != "m"
fun b(f: F) = use(F::ext, f) != 1
