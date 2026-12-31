package forms.ps6
import java.util.function.Function
class F(val message: String, val n: Int)
class L<E>(val e: E) { fun map(vararg f: Function<in E, *>) = 1; fun mbp(f: Function<in E, *>) = 1 }
fun c(f: L<F>) = f.map(F::message)
fun d(f: L<F>) = f.map(F::message, F::n)
