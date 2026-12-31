package forms.pr1
import java.util.function.Function
class F(val message: String, var n: Int)
class L<E>(val e: E) {
    fun map(vararg f: Function<in E, *>) = f.map { it.apply(e) }
}
fun b(f: F) = L(f).map(F::message, F::n) != listOf("m", 6)
