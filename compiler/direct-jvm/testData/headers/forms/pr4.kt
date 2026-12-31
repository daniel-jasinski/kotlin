package forms.pr4
import java.util.function.Function
class F(val message: String, var n: Int)
class L<E>(val e: E) {
    fun map(vararg f: Function<in E, *>) = f.map { it.apply(e) }
    fun <V> map(f: Function<in E, V>): Pair<String, V> = "one" to f.apply(e)
}
fun b(f: F) = L(f).map(F::message) != listOf("m")
