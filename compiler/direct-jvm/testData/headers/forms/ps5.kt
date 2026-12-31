package forms.ps5
import java.util.function.Function
class F(val message: String, val n: Int)
class L<E>(val e: E) { fun map(vararg f: Function<in E, *>) = 1; fun mbp(f: Function<in E, *>) = 1 }
fun b(f: F) = L(f).map(F::message)
fun c(f: F) = L(f).mbp(F::message)
fun d(f: F) = L(f).mbp(F::n)
