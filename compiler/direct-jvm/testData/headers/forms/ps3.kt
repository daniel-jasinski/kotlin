package forms.ps3
import java.util.function.Function
class F(val message: String, val n: Int)
class L<E>(val e: E) { fun map(vararg f: Function<in E, *>) = 1 }
fun b(f: F) = L(f).map(F::message, F::n)
