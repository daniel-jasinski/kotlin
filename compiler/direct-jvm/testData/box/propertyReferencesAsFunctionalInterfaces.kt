// WITH_STDLIB
import java.util.function.Function
import java.util.function.Supplier

class F(val message: String, var n: Int, val o: Int?) { override fun toString() = message }
val F.ext get() = message.length
fun interface K<T, R> { fun map(t: T): R }
fun interface I<T> { fun map(t: T): Int }
fun <T, R> use(k: K<T, R>, t: T) = k.map(t)
class L<E>(val e: E) {
    fun map(vararg f: Function<in E, *>) = f.map { it.apply(e) }
    fun <V> map(f: Function<in E, V>): Pair<String, V> = "one" to f.apply(e)
}

fun box(): String {
    val f = F("m", 1, null)
    if (use(F::message, f) != "m" || use(F::ext, f) != 1 || K<F, Any?>(F::o).map(f) != null) return "Kotlin interface"
    val n = I(F::n)
    f.n = 5
    if (n.map(f) != 5) return "primitive"
    val s = Supplier(f::n)
    f.n = 6
    if (s.get() != 6 || Supplier<Any?>(f::ext).get() != 1) return "bound receiver"
    val l = listOf(F("b", 2, 1), F("a", 2, 1), F("c", 1, 1))
    if (l.stream().map(F::message).toList() != listOf("b", "a", "c") || l.stream().mapToInt(F::n).sum() != 5) return "stream"
    if (l.sortedWith(java.util.Comparator.comparing(F::n).thenComparing(F::message)).toString() != "[c, a, b]") return "comparator"
    if (L(f).map(F::message) != listOf("m") || L(f).map(F::message, F::n) != listOf("m", 6)) return "overloads"
    return "OK"
}
