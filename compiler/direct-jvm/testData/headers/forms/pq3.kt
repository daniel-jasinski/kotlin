package forms.pq3
import java.util.function.Supplier
class F(val message: String, var n: Int, val o: Int?)
val F.ext get() = message.length
fun a(f: F) = Supplier<Any?>(f::ext).get() != 1
fun b(f: F) = Supplier(f::n).get() != 6
fun c(f: F) { val s = Supplier(f::n); s.get() != 6 }
